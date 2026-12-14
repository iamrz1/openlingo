package dev.openlingo.shared.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import dev.openlingo.shared.voice.AudioClip
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.add
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"

private const val API_KEY_HEADER = "x-goog-api-key"
private const val MAX_MODEL_PAGES = 10

// Gemini answers 500 and 503 when a model is overloaded, and a second try usually works.
private val RETRYABLE_STATUSES = setOf(500, 502, 503, 504)
private val RETRY_DELAYS_MS = listOf(1_000L, 3_000L)

// Models that list generateContent but are neither text nor speech models the app can use.
private val UNUSED_MODEL_WORDS = listOf("image", "audio", "live", "embedding", "robotics", "computer-use")

/** GEMINI_VOICES are the prebuilt voices listed in Google's docs. They are not tied to a language. */
val GEMINI_VOICES = listOf(
    "Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda", "Orus", "Aoede", "Callirrhoe", "Autonoe",
    "Enceladus", "Iapetus", "Umbriel", "Algieba", "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar",
    "Alnilam", "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi", "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat",
)

private const val DEFAULT_VOICE = "Kore"

// Google's docs show two shapes for choosing a voice: a nested prebuilt voice config, and a plain voice field.
// BOTH sends the two together, so a model that only knows one of them still applies the voice instead of picking its own.
// A strict server may reject the unknown field with a 400, and then the single shapes are tried.
private enum class VoiceShape { BOTH, NESTED, FLAT }

@OptIn(ExperimentalEncodingApi::class)
class GeminiProvider(
    private val http: HttpClient,
    private val baseUrl: String = GEMINI_BASE_URL,
) : AiProvider {
    override val id = "gemini"
    override val name = "Google Gemini"
    override val supportsSpeech = true
    override val voices = GEMINI_VOICES
    override val defaultVoice = DEFAULT_VOICE

    // the shape the server accepted last, so the next request does not have to find it again
    private var acceptedShape: VoiceShape? = null
    override val keyHelp = KeyHelp(
        consoleUrl = "https://aistudio.google.com/app/apikey",
        steps = listOf(
            "Open Google AI Studio and sign in with your Google account.",
            "Choose Create API key. Pick a project or let it create one.",
            "Copy the key.",
            "Come back here and paste it below.",
        ),
    )

    override suspend fun validateKey(apiKey: String) {
        val response = guarded {
            http.get("$baseUrl/models") {
                header(API_KEY_HEADER, apiKey)
                parameter("pageSize", 1)
            }
        }
        if (response.status.value != 200) throw mapGeminiError(response.status.value, response.bodyAsText())
    }

    override suspend fun listModels(apiKey: String): List<AiModel> {
        val models = mutableListOf<AiModel>()
        var pageToken: String? = null
        repeat(MAX_MODEL_PAGES) {
            val token = pageToken
            val response = guarded {
                http.get("$baseUrl/models") {
                    header(API_KEY_HEADER, apiKey)
                    parameter("pageSize", 1000)
                    if (token != null) parameter("pageToken", token)
                }
            }
            val body = response.bodyAsText()
            if (response.status.value != 200) throw mapGeminiError(response.status.value, body)

            val page = parseObject(body)
            page["models"]?.jsonArray?.forEach { element -> parseModel(element.jsonObject)?.let(models::add) }
            pageToken = page["nextPageToken"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotEmpty() }
            if (pageToken == null) return models
        }
        return models
    }

    override suspend fun generateJson(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        prompt: String,
    ): String {
        val body = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", systemInstruction) } }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { addJsonObject { put("text", prompt) } }
                }
            }
            putJsonObject("generationConfig") { put("responseMimeType", "application/json") }
        }

        // the key goes in a header instead of the query string so it never ends up in URLs or logs
        val response = send {
            http.post("$baseUrl/models/$modelId:generateContent") {
                header(API_KEY_HEADER, apiKey)
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        val text = response.bodyAsText()
        if (response.status.value != 200) throw mapGeminiError(response.status.value, text)
        return extractText(text)
    }

    override suspend fun synthesize(apiKey: String, modelId: String, voice: String?, text: String): AudioClip {
        val chosen = voice ?: DEFAULT_VOICE
        val shapes = acceptedShape?.let { listOf(it) + (VoiceShape.entries - it) } ?: VoiceShape.entries

        var failure: AiException? = null
        for (shape in shapes) {
            val response = send {
                http.post("$baseUrl/models/$modelId:generateContent") {
                    header(API_KEY_HEADER, apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(speechBody(text, chosen, shape).toString())
                }
            }
            val body = response.bodyAsText()
            if (response.status.value == 200) {
                acceptedShape = shape
                return extractAudio(body)
            }
            failure = mapGeminiError(response.status.value, body)
            // a 400 can mean the voice field was not understood, so the next shape gets a try
            if (response.status.value != 400) break
        }
        throw checkNotNull(failure)
    }

    // The ids change with every release, so this only prefers a cheap, fast "latest" alias and falls back to the first model.
    override fun defaultModel(models: List<AiModel>): AiModel? {
        val preferences = listOf<(String) -> Boolean>(
            { "flash-lite" in it && "latest" in it },
            { "flash" in it && "latest" in it },
            { "flash" in it },
            { true },
        )
        for (matches in preferences) {
            models.firstOrNull { matches(it.id) }?.let { return it }
        }
        return null
    }

    // Pronunciation is the point of the voice, so the full model comes before the lite one.
    override fun defaultSpeechModel(models: List<AiModel>): AiModel? {
        val preferences = listOf<(String) -> Boolean>(
            { "flash" in it && "lite" !in it },
            { "flash" in it },
            { true },
        )
        for (matches in preferences) {
            models.firstOrNull { matches(it.id) }?.let { return it }
        }
        return null
    }

    private fun speechBody(text: String, voice: String, shape: VoiceShape) = buildJsonObject {
        putJsonArray("contents") {
            addJsonObject {
                put("role", "user")
                putJsonArray("parts") { addJsonObject { put("text", text) } }
            }
        }
        putJsonObject("generationConfig") {
            putJsonArray("responseModalities") { add("AUDIO") }
            putJsonObject("speechConfig") {
                putJsonObject("voiceConfig") {
                    if (shape != VoiceShape.FLAT) putJsonObject("prebuiltVoiceConfig") { put("voiceName", voice) }
                    if (shape != VoiceShape.NESTED) put("voice", voice)
                }
            }
        }
    }

    private fun extractAudio(responseBody: String): AudioClip {
        val parts = parseObject(responseBody)["candidates"]
            ?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray.orEmpty()
        val inline = parts.firstNotNullOfOrNull { it.jsonObject["inlineData"]?.jsonObject }
        val data = inline?.get("data")?.jsonPrimitive?.contentOrNull
            ?: throw AiException(AiFailure.MalformedResponse, "Gemini returned no audio. Try another voice model.")
        val bytes = try {
            Base64.decode(data)
        } catch (e: IllegalArgumentException) {
            throw AiException(AiFailure.MalformedResponse, "Gemini returned audio the app could not read.", e)
        }
        return parseAudio(bytes, inline["mimeType"]?.jsonPrimitive?.contentOrNull)
    }

    private fun parseModel(model: JsonObject): AiModel? {
        val id = model["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") ?: return null
        val methods = model["supportedGenerationMethods"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        if ("generateContent" !in methods) return null
        if (UNUSED_MODEL_WORDS.any { it in id }) return null
        val label = model["displayName"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: id
        return AiModel(id, label, if ("tts" in id) ModelKind.SPEECH else ModelKind.TEXT)
    }

    /** send runs the request, and runs it again after a short wait while the server reports a transient error. */
    private suspend fun send(block: suspend () -> HttpResponse): HttpResponse {
        var response = guarded(block)
        for (wait in RETRY_DELAYS_MS) {
            if (response.status.value !in RETRYABLE_STATUSES) break
            delay(wait)
            response = guarded(block)
        }
        return response
    }

    private suspend fun guarded(block: suspend () -> HttpResponse): HttpResponse =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AiException(AiFailure.Offline, "Could not reach Gemini. Check your connection.", e)
        }

    private fun parseObject(body: String): JsonObject =
        try {
            Json.parseToJsonElement(body).jsonObject
        } catch (e: IllegalArgumentException) {
            throw AiException(AiFailure.MalformedResponse, "Gemini returned an unreadable answer.", e)
        }

    private fun extractText(responseBody: String): String {
        val text = parseObject(responseBody)["candidates"]
            ?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
        return text ?: throw AiException(AiFailure.MalformedResponse, "Gemini returned an empty or unreadable answer.")
    }
}

/**
 * mapGeminiError turns a non-200 response into an exception with a message fit for the UI.
 * The HTTP status and Google's own error text are appended, so a failure can be told apart from another one.
 */
fun mapGeminiError(status: Int, body: String): AiException {
    val reason = when {
        status == 401 || status == 403 -> AiFailure.InvalidKey
        status == 400 && body.contains("API key not valid", ignoreCase = true) -> AiFailure.InvalidKey
        status == 429 -> AiFailure.QuotaExceeded
        status == 404 -> AiFailure.ModelUnavailable
        status in 500..599 -> AiFailure.TemporaryFailure
        else -> AiFailure.Unknown
    }
    val message = when (reason) {
        AiFailure.InvalidKey -> "The API key was rejected. Check it and try again."
        AiFailure.QuotaExceeded -> "The Gemini quota is used up. Try again later or switch model."
        AiFailure.ModelUnavailable -> "This model is not available. Pick another one."
        AiFailure.TemporaryFailure -> "Gemini is having problems. Try again in a moment or switch model."
        else -> "Gemini rejected the request. If it keeps happening, try another model."
    }
    return AiException(reason, "$message (${errorDetail(status, body)})")
}

private fun errorDetail(status: Int, body: String): String {
    val text = try {
        Json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
    } catch (e: IllegalArgumentException) {
        null
    }?.trim()?.takeIf { it.isNotEmpty() }
    return if (text == null) "HTTP $status" else "HTTP $status: ${text.take(200)}"
}
