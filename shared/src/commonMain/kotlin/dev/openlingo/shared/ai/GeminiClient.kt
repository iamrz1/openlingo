package dev.openlingo.shared.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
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

interface GeminiClient {
    /** validateApiKey lists models, which costs nothing, and throws [GeminiException] if the key is rejected. */
    suspend fun validateApiKey(apiKey: String)

    /** generateJson returns the JSON text of the first candidate for the given prompt. */
    suspend fun generateJson(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        prompt: String,
    ): String
}

class KtorGeminiClient(
    private val http: HttpClient,
    private val baseUrl: String = GEMINI_BASE_URL,
) : GeminiClient {

    override suspend fun validateApiKey(apiKey: String) {
        val response = guarded { http.get("$baseUrl/models") { header(API_KEY_HEADER, apiKey) } }
        if (response.status.value != 200) throw mapGeminiError(response.status.value, response.bodyAsText())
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

    private suspend fun guarded(block: suspend () -> HttpResponse): HttpResponse =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw GeminiException(GeminiFailure.Offline, "Could not reach Gemini. Check your connection.", e)
        }

    private fun extractText(responseBody: String): String {
        val text = try {
            Json.parseToJsonElement(responseBody).jsonObject["candidates"]
                ?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.contentOrNull
        } catch (e: IllegalArgumentException) {
            null
        }
        return text ?: throw GeminiException(GeminiFailure.MalformedResponse, "Gemini returned an empty or unreadable answer.")
    }
}
