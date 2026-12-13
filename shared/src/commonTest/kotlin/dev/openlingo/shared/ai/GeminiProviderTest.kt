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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeminiProviderTest {
    private fun provider(
        status: HttpStatusCode,
        body: String = "{}",
        onRequest: (HttpRequestData) -> Unit = {},
    ): GeminiProvider {
        val engine = MockEngine { request ->
            onRequest(request)
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        return GeminiProvider(HttpClient(engine), baseUrl = "https://example.test/v1beta")
    }

    private suspend fun failureOf(status: HttpStatusCode, body: String = "{}"): AiFailure {
        val e = assertFailsWith<AiException> { provider(status, body).validateKey("key") }
        return e.reason
    }

    @Test
    fun validateKeyListsModelsWithKeyHeader() = runTest {
        var seen: HttpRequestData? = null

        provider(HttpStatusCode.OK) { seen = it }.validateKey("secret")

        assertEquals(HttpMethod.Get, seen?.method)
        assertEquals("/v1beta/models", seen?.url?.encodedPath)
        assertEquals("secret", seen?.headers?.get("x-goog-api-key"))
        assertTrue(seen?.url?.encodedQuery?.contains("secret") == false, "the key must not be sent in the URL")
    }

    @Test
    fun mapsErrorStatuses() = runTest {
        assertEquals(AiFailure.InvalidKey, failureOf(HttpStatusCode.Forbidden))
        assertEquals(
            AiFailure.InvalidKey,
            failureOf(HttpStatusCode.BadRequest, """{"error":{"message":"API key not valid."}}"""),
        )
        assertEquals(AiFailure.QuotaExceeded, failureOf(HttpStatusCode.TooManyRequests))
        assertEquals(AiFailure.ModelUnavailable, failureOf(HttpStatusCode.NotFound))
        assertEquals(AiFailure.TemporaryFailure, failureOf(HttpStatusCode.ServiceUnavailable))
        assertEquals(AiFailure.Unknown, failureOf(HttpStatusCode.BadRequest))
    }

    @Test
    fun listModelsKeepsTextModelsAndDropsTheRest() = runTest {
        val body = """
            {"models": [
              {"name": "models/gemini-a", "displayName": "Gemini A", "supportedGenerationMethods": ["generateContent", "countTokens"]},
              {"name": "models/gemini-a-tts", "displayName": "Gemini A TTS", "supportedGenerationMethods": ["generateContent"]},
              {"name": "models/text-embedding-1", "displayName": "Embedding", "supportedGenerationMethods": ["embedContent"]},
              {"name": "models/gemini-b", "supportedGenerationMethods": ["generateContent"]},
              {"name": "models/old-model", "displayName": "Old", "supportedGenerationMethods": ["predict"]}
            ]}
        """.trimIndent()
        var seen: HttpRequestData? = null

        val models = provider(HttpStatusCode.OK, body) { seen = it }.listModels("secret")

        assertEquals(listOf(AiModel("gemini-a", "Gemini A"), AiModel("gemini-b", "gemini-b")), models)
        assertEquals("secret", seen?.headers?.get("x-goog-api-key"))
    }

    @Test
    fun listModelsFollowsPages() = runTest {
        val tokens = mutableListOf<String?>()
        val engine = MockEngine { request ->
            val token = request.url.parameters["pageToken"]
            tokens += token
            val body = if (token == null) {
                """{"models":[{"name":"models/m1","supportedGenerationMethods":["generateContent"]}],"nextPageToken":"p2"}"""
            } else {
                """{"models":[{"name":"models/m2","supportedGenerationMethods":["generateContent"]}]}"""
            }
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        val models = GeminiProvider(HttpClient(engine), "https://example.test/v1beta").listModels("k")

        assertEquals(listOf("m1", "m2"), models.map { it.id })
        assertEquals(listOf(null, "p2"), tokens)
    }

    @Test
    fun listModelsRejectsAnUnreadableAnswer() = runTest {
        val e = assertFailsWith<AiException> { provider(HttpStatusCode.OK, "<html>").listModels("k") }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun defaultModelPrefersACheapLatestAliasButNeverDependsOnOne() {
        val p = provider(HttpStatusCode.OK)

        assertEquals(
            "x-flash-lite-latest",
            p.defaultModel(listOf(AiModel("x-pro-latest", "p"), AiModel("x-flash-latest", "f"), AiModel("x-flash-lite-latest", "l")))?.id,
        )
        assertEquals("x-flash-9", p.defaultModel(listOf(AiModel("x-pro-9", "p"), AiModel("x-flash-9", "f")))?.id)
        assertEquals("other", p.defaultModel(listOf(AiModel("other", "o"), AiModel("another", "a")))?.id)
        assertNull(p.defaultModel(emptyList()))
    }

    @Test
    fun generateJsonReturnsFirstCandidateText() = runTest {
        var seen: HttpRequestData? = null
        val response = """{"candidates":[{"content":{"parts":[{"text":"{\"ok\":true}"}]}}]}"""

        val text = provider(HttpStatusCode.OK, response) { seen = it }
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
        val e = assertFailsWith<AiException> {
            provider(HttpStatusCode.OK, """{"candidates":[]}""").generateJson("k", "m", "s", "p")
        }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun networkFailureIsOffline() = runTest {
        val engine = MockEngine { throw RuntimeException("boom") }
        val failing = GeminiProvider(HttpClient(engine), "https://example.test/v1beta")

        val e = assertFailsWith<AiException> { failing.validateKey("k") }

        assertEquals(AiFailure.Offline, e.reason)
    }

    @Test
    fun showsWhereToGetAKey() {
        val help = provider(HttpStatusCode.OK).keyHelp

        assertEquals("https://aistudio.google.com/app/apikey", help.consoleUrl)
        assertNotNull(help.steps.firstOrNull())
    }
}
