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
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalEncodingApi::class)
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
    fun listModelsKeepsTextAndSpeechModelsAndDropsTheRest() = runTest {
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

        assertEquals(
            listOf(
                AiModel("gemini-a", "Gemini A"),
                AiModel("gemini-a-tts", "Gemini A TTS", ModelKind.SPEECH),
                AiModel("gemini-b", "gemini-b"),
            ),
            models,
        )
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

    private fun audioReply(bytes: ByteArray, mime: String = "audio/L16;codec=pcm;rate=24000") =
        """{"candidates":[{"content":{"parts":[{"inlineData":{"mimeType":"$mime","data":"${Base64.encode(bytes)}"}}]}}]}"""

    @Test
    fun synthesizeAsksForAudioWithAPrebuiltVoice() = runTest {
        var seen: HttpRequestData? = null

        provider(HttpStatusCode.OK, audioReply(byteArrayOf(1, 0, 2, 0))) { seen = it }
            .synthesize("secret", "voice-model", null, "Jsem doma.")

        assertEquals("/v1beta/models/voice-model:generateContent", seen?.url?.encodedPath)
        assertEquals("secret", seen?.headers?.get("x-goog-api-key"))
        val sent = (seen?.body as TextContent).text.replace(" ", "")
        assertTrue(sent.contains(""""responseModalities":["AUDIO"]"""))
        assertTrue(sent.contains(""""prebuiltVoiceConfig":{"voiceName":"Kore"}"""))
        assertTrue(sent.contains(""""voice":"Kore""""), "the plain voice field goes along, for models that only read that one")
        assertTrue(sent.contains("Jsemdoma."))
    }

    @Test
    fun synthesizeReturnsTheDecodedPcm() = runTest {
        val clip = provider(HttpStatusCode.OK, audioReply(byteArrayOf(1, 0, 2, 0), "audio/L16;rate=16000"))
            .synthesize("k", "m", null, "Ahoj")

        assertContentEquals(byteArrayOf(1, 0, 2, 0), clip.pcm)
        assertEquals(16_000, clip.sampleRate)
    }

    @Test
    fun synthesizeFallsBackToTheSingleVoiceShapesAfterBadRequests() = runTest {
        val bodies = mutableListOf<String>()
        val engine = MockEngine { request ->
            bodies += (request.body as TextContent).text
            if (bodies.size < 3) {
                respond("{}", HttpStatusCode.BadRequest, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respond(audioReply(byteArrayOf(5, 0)), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }

        val clip = GeminiProvider(HttpClient(engine), "https://example.test/v1beta").synthesize("k", "m", null, "Ahoj")

        assertContentEquals(byteArrayOf(5, 0), clip.pcm)
        assertEquals(3, bodies.size)
        assertTrue(bodies[0].contains("prebuiltVoiceConfig") && bodies[0].contains(""""voice":"Kore""""), "both together first")
        assertTrue(bodies[1].contains("prebuiltVoiceConfig") && !bodies[1].contains(""""voice":"""))
        assertTrue(!bodies[2].contains("prebuiltVoiceConfig") && bodies[2].contains(""""voice":"Kore""""))
    }

    @Test
    fun synthesizeRemembersTheVoiceShapeTheServerAccepted() = runTest {
        val bodies = mutableListOf<String>()
        val engine = MockEngine { request ->
            val body = (request.body as TextContent).text
            bodies += body
            // a strict server: it rejects the request when both fields are there
            if (body.contains("prebuiltVoiceConfig") && body.contains(""""voice":""")) {
                respond("{}", HttpStatusCode.BadRequest, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respond(audioReply(byteArrayOf(5, 0)), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val provider = GeminiProvider(HttpClient(engine), "https://example.test/v1beta")

        provider.synthesize("k", "m", null, "Ahoj")
        provider.synthesize("k", "m", null, "Dobrý den")

        assertEquals(3, bodies.size, "two requests for the first clip, one for the second")
        assertTrue(!bodies[2].contains(""""voice":"""), "the second clip goes straight to the accepted shape")
    }

    @Test
    fun synthesizeUsesTheChosenVoice() = runTest {
        var seen: HttpRequestData? = null

        provider(HttpStatusCode.OK, audioReply(byteArrayOf(1, 0))) { seen = it }.synthesize("k", "m", "Puck", "Ahoj")

        val sent = (seen?.body as TextContent).text
        assertTrue(sent.contains(""""voiceName":"Puck""""))
        assertFalse(sent.contains("Kore"))
    }

    @Test
    fun offersThirtyDistinctVoicesAndTheDefaultIsOneOfThem() {
        val p = provider(HttpStatusCode.OK)

        assertEquals(30, p.voices.size)
        assertEquals(p.voices.size, p.voices.toSet().size)
        assertTrue(p.defaultVoice in p.voices)
    }

    @Test
    fun synthesizeDoesNotRetryOtherErrors() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("{}", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        val e = assertFailsWith<AiException> {
            GeminiProvider(HttpClient(engine), "https://example.test/v1beta").synthesize("k", "m", null, "Ahoj")
        }

        assertEquals(AiFailure.QuotaExceeded, e.reason)
        assertEquals(1, calls)
    }

    @Test
    fun synthesizeRejectsAReplyWithoutAudio() = runTest {
        val e = assertFailsWith<AiException> {
            provider(HttpStatusCode.OK, """{"candidates":[{"content":{"parts":[{"text":"hi"}]}}]}""")
                .synthesize("k", "m", null, "Ahoj")
        }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun defaultSpeechModelPrefersTheFullFlashModelOverTheLiteOne() {
        val p = provider(HttpStatusCode.OK)
        val models = listOf(
            AiModel("x-pro-tts", "p", ModelKind.SPEECH),
            AiModel("x-flash-lite-tts", "l", ModelKind.SPEECH),
            AiModel("x-flash-tts", "f", ModelKind.SPEECH),
        )

        assertEquals("x-flash-tts", p.defaultSpeechModel(models)?.id)
        assertEquals("x-flash-lite-tts", p.defaultSpeechModel(models.filter { "lite" in it.id || "pro" in it.id })?.id)
        assertEquals("x-pro-tts", p.defaultSpeechModel(models.filter { "pro" in it.id })?.id)
        assertNull(p.defaultSpeechModel(emptyList()))
    }

    private val textReply = """{"candidates":[{"content":{"parts":[{"text":"{\"ok\":true}"}]}}]}"""
    private val overloaded = """{"error":{"code":503,"message":"The model is overloaded. Please try again later.","status":"UNAVAILABLE"}}"""

    // answers with the given statuses in order, then with the last one again
    private fun sequence(vararg replies: Pair<HttpStatusCode, String>, calls: MutableList<Int> = mutableListOf()): GeminiProvider {
        val engine = MockEngine {
            val (status, body) = replies[minOf(calls.size, replies.size - 1)]
            calls += status.value
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        return GeminiProvider(HttpClient(engine), "https://example.test/v1beta")
    }

    @Test
    fun generateJsonRetriesATransientServerError() = runTest {
        val calls = mutableListOf<Int>()
        val p = sequence(
            HttpStatusCode.ServiceUnavailable to overloaded,
            HttpStatusCode.InternalServerError to "{}",
            HttpStatusCode.OK to textReply,
            calls = calls,
        )

        val text = p.generateJson("k", "m", "s", "p")

        assertEquals("""{"ok":true}""", text)
        assertEquals(listOf(503, 500, 200), calls)
    }

    @Test
    fun generateJsonGivesUpAfterThreeAttemptsAndSaysWhatGoogleReported() = runTest {
        val calls = mutableListOf<Int>()
        val p = sequence(HttpStatusCode.ServiceUnavailable to overloaded, calls = calls)

        val e = assertFailsWith<AiException> { p.generateJson("k", "m", "s", "p") }

        assertEquals(AiFailure.TemporaryFailure, e.reason)
        assertEquals(3, calls.size)
        assertTrue(e.message.orEmpty().contains("HTTP 503: The model is overloaded."))
    }

    @Test
    fun generateJsonDoesNotRetryOtherErrors() = runTest {
        for (status in listOf(HttpStatusCode.BadRequest, HttpStatusCode.TooManyRequests, HttpStatusCode.NotFound)) {
            val calls = mutableListOf<Int>()

            assertFailsWith<AiException> { sequence(status to "{}", calls = calls).generateJson("k", "m", "s", "p") }

            assertEquals(1, calls.size, "status ${status.value}")
        }
    }

    @Test
    fun errorsWithoutAGoogleMessageStillShowTheStatus() = runTest {
        val e = assertFailsWith<AiException> {
            provider(HttpStatusCode.BadRequest, "<html>nope</html>").generateJson("k", "m", "s", "p")
        }

        assertEquals(AiFailure.Unknown, e.reason)
        assertTrue(e.message.orEmpty().endsWith("(HTTP 400)"))
    }

    @Test
    fun aVeryLongGoogleMessageIsShortened() = runTest {
        val body = """{"error":{"message":"${"x".repeat(1000)}"}}"""

        val e = assertFailsWith<AiException> { provider(HttpStatusCode.BadRequest, body).generateJson("k", "m", "s", "p") }

        assertTrue(e.message.orEmpty().length < 400)
    }
}
