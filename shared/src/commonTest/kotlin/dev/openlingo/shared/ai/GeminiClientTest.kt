package dev.openlingo.shared.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GeminiClientTest {
    private fun client(
        status: HttpStatusCode,
        body: String = "{}",
        onRequest: (HttpRequestData) -> Unit = {},
    ): KtorGeminiClient {
        val engine = MockEngine { request ->
            onRequest(request)
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        return KtorGeminiClient(HttpClient(engine), baseUrl = "https://example.test/v1beta")
    }

    private suspend fun failureOf(status: HttpStatusCode, body: String = "{}"): GeminiFailure {
        val e = assertFailsWith<GeminiException> { client(status, body).validateApiKey("key") }
        return e.reason
    }

    @Test
    fun validateApiKeyListsModelsWithKeyHeader() = runTest {
        var seen: HttpRequestData? = null

        client(HttpStatusCode.OK) { seen = it }.validateApiKey("secret")

        assertEquals(HttpMethod.Get, seen?.method)
        assertEquals("/v1beta/models", seen?.url?.encodedPath)
        assertEquals("secret", seen?.headers?.get("x-goog-api-key"))
        assertEquals("", seen?.url?.encodedQuery, "the key must not be sent in the URL")
    }

    @Test
    fun mapsErrorStatuses() = runTest {
        assertEquals(GeminiFailure.InvalidKey, failureOf(HttpStatusCode.Forbidden))
        assertEquals(
            GeminiFailure.InvalidKey,
            failureOf(HttpStatusCode.BadRequest, """{"error":{"message":"API key not valid."}}"""),
        )
        assertEquals(GeminiFailure.QuotaExceeded, failureOf(HttpStatusCode.TooManyRequests))
        assertEquals(GeminiFailure.ModelUnavailable, failureOf(HttpStatusCode.NotFound))
        assertEquals(GeminiFailure.TemporaryFailure, failureOf(HttpStatusCode.ServiceUnavailable))
        assertEquals(GeminiFailure.Unknown, failureOf(HttpStatusCode.BadRequest))
    }

    @Test
    fun generateJsonReturnsFirstCandidateText() = runTest {
        var seen: HttpRequestData? = null
        val response = """{"candidates":[{"content":{"parts":[{"text":"{\"ok\":true}"}]}}]}"""

        val text = client(HttpStatusCode.OK, response) { seen = it }
            .generateJson("secret", "gemini-test", "be brief", "hello")

        assertEquals("""{"ok":true}""", text)
        assertEquals("/v1beta/models/gemini-test:generateContent", seen?.url?.encodedPath)
        val sent = (seen?.body as TextContent).text
        assertTrue(sent.contains("application/json"))
        assertTrue(sent.contains("be brief"))
        assertTrue(sent.contains("hello"))
    }

    @Test
    fun generateJsonRejectsAnswerWithoutText() = runTest {
        val e = assertFailsWith<GeminiException> {
            client(HttpStatusCode.OK, """{"candidates":[]}""").generateJson("k", "m", "s", "p")
        }

        assertEquals(GeminiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun networkFailureIsOffline() = runTest {
        val engine = MockEngine { throw RuntimeException("boom") }
        val failing = KtorGeminiClient(HttpClient(engine), baseUrl = "https://example.test/v1beta")

        val e = assertFailsWith<GeminiException> { failing.validateApiKey("k") }

        assertEquals(GeminiFailure.Offline, e.reason)
    }
}
