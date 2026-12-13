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
import kotlinx.coroutines.CancellationException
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

// Models that list generateContent but do not return the JSON text the app needs.
private val NON_TEXT_MODEL_WORDS = listOf("tts", "image", "audio", "live", "embedding", "robotics", "computer-use")

class GeminiProvider(
    private val http: HttpClient,
    private val baseUrl: String = GEMINI_BASE_URL,
) : AiProvider {
    override val id = "gemini"
    override val name = "Google Gemini"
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
        val response = guarded {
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

    private fun parseModel(model: JsonObject): AiModel? {
        val id = model["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") ?: return null
        val methods = model["supportedGenerationMethods"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        if ("generateContent" !in methods) return null
        if (NON_TEXT_MODEL_WORDS.any { it in id }) return null
        val label = model["displayName"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: id
        return AiModel(id, label)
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

/** mapGeminiError turns a non-200 response into an exception with a message fit for the UI. */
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
        AiFailure.TemporaryFailure -> "Gemini is having problems. Try again in a moment."
        else -> "Gemini rejected the request (HTTP $status). If it keeps happening, try another model."
    }
    return AiException(reason, message)
}
