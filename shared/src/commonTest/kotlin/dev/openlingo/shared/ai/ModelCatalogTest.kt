package dev.openlingo.shared.ai

import dev.openlingo.shared.FAKE_PROVIDER
import dev.openlingo.shared.FakeKeyStore
import dev.openlingo.shared.FakeModelCache
import dev.openlingo.shared.FakeProvider
import dev.openlingo.shared.FakeSettings
import dev.openlingo.shared.catalog
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelCatalogTest {
    private val a = AiModel("model-a", "Model A")
    private val b = AiModel("model-b", "Model B")

    @Test
    fun refreshLoadsTheLiveListAndCachesIt() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val cache = FakeModelCache()
        val catalog = catalog(provider, cache = cache)

        catalog.refresh()

        val state = catalog.state.value
        assertEquals(listOf(a, b), state.models)
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals(listOf(a, b), cache.lists[FAKE_PROVIDER])
    }

    @Test
    fun refreshChoosesTheProvidersDefaultWhenNothingIsChosen() = runTest {
        val provider = FakeProvider().apply { models = listOf(b, a) }
        val settings = FakeSettings(model = null)
        val catalog = catalog(provider, settings = settings)

        catalog.refresh()

        assertEquals("model-b", catalog.state.value.selectedId)
        assertEquals("model-b", settings.selectedModel(FAKE_PROVIDER))
        assertNull(catalog.state.value.notice)
    }

    @Test
    fun refreshKeepsAChoiceThatIsStillListed() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"))

        catalog.refresh()

        assertEquals("model-b", catalog.state.value.selectedId)
    }

    @Test
    fun refreshSwitchesAndExplainsWhenTheChosenModelIsGone() = runTest {
        val provider = FakeProvider().apply { models = listOf(a) }
        val settings = FakeSettings(model = "retired-model")
        val catalog = catalog(provider, settings = settings)

        catalog.refresh()

        val state = catalog.state.value
        assertEquals("model-a", state.selectedId)
        assertEquals("model-a", settings.selectedModel(FAKE_PROVIDER))
        assertTrue(state.notice.orEmpty().contains("retired-model"))
    }

    @Test
    fun aFailedRefreshKeepsTheLastKnownList() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a, b) }
        val catalog = catalog(provider, cache = cache)
        catalog.restore()
        provider.listFailure = AiException(AiFailure.Offline, "No connection.")

        catalog.refresh()

        val state = catalog.state.value
        assertEquals(listOf(a, b), state.models)
        assertEquals("No connection.", state.error)
        assertFalse(state.loading)
    }

    @Test
    fun withoutAKeyItSaysSoAndDoesNotCallTheProvider() = runTest {
        val provider = FakeProvider()
        val catalog = catalog(provider, keys = FakeKeyStore(key = null))

        catalog.refresh()

        assertEquals(0, provider.listCalls)
        assertTrue(catalog.state.value.error.orEmpty().contains("Settings"))
    }

    @Test
    fun anEmptyListIsAnErrorAndKeepsTheOldOne() = runTest {
        val provider = FakeProvider().apply { models = emptyList() }
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a) }
        val catalog = catalog(provider, cache = cache)
        catalog.restore()

        catalog.refresh()

        assertEquals(listOf(a), catalog.state.value.models)
        assertNotNull(catalog.state.value.error)
        assertEquals(listOf(a), cache.lists[FAKE_PROVIDER])
    }

    @Test
    fun selectSavesTheChoice() = runTest {
        val settings = FakeSettings()
        val catalog = catalog(FakeProvider(), settings = settings)

        catalog.select("model-b")

        assertEquals("model-b", catalog.state.value.selectedId)
        assertEquals("model-b", settings.selectedModel(FAKE_PROVIDER))
    }

    @Test
    fun restoreWorksOffline() = runTest {
        val provider = FakeProvider()
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"), cache = cache)

        catalog.restore()

        val state = catalog.state.value
        assertEquals("Fake AI", state.providerName)
        assertEquals(listOf(a, b), state.models)
        assertEquals(b, state.selected)
        assertEquals(0, provider.listCalls)
    }

    @Test
    fun selectedFallsBackToTheBareIdWhenTheListIsNotLoaded() = runTest {
        val catalog = catalog(FakeProvider(), settings = FakeSettings(model = "model-x"))

        catalog.restore()

        assertEquals(AiModel("model-x", "model-x"), catalog.state.value.selected)
    }

    @Test
    fun resolveReturnsTheChosenModelWithoutTheNetwork() = runTest {
        val provider = FakeProvider()
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"))

        assertEquals("model-b", catalog.resolveModelId())
        assertEquals(0, provider.listCalls)
    }

    @Test
    fun resolveLoadsTheListWhenNothingIsChosen() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = null))

        assertEquals("model-a", catalog.resolveModelId())
        assertEquals(1, provider.listCalls)
    }

    @Test
    fun resolveFailsClearlyWhenNoModelCanBeFound() = runTest {
        val provider = FakeProvider().apply { listFailure = AiException(AiFailure.Offline, "No connection.") }
        val catalog = catalog(provider, settings = FakeSettings(model = null))

        val e = assertFailsWith<AiException> { catalog.resolveModelId() }

        assertEquals(AiFailure.ModelUnavailable, e.reason)
    }

    private val voiceA = AiModel("voice-a", "Voice A", ModelKind.SPEECH)
    private val voiceB = AiModel("voice-b", "Voice B", ModelKind.SPEECH)

    @Test
    fun refreshSplitsTextAndVoiceModels() = runTest {
        val provider = FakeProvider().apply {
            models = listOf(a, b)
            speechModels = listOf(voiceA, voiceB)
        }
        val cache = FakeModelCache()
        val catalog = catalog(provider, cache = cache)

        catalog.refresh()

        val state = catalog.state.value
        assertEquals(listOf(a, b), state.models)
        assertEquals(listOf(voiceA, voiceB), state.speechModels)
        assertEquals(listOf(a, b, voiceA, voiceB), cache.lists[FAKE_PROVIDER])
    }

    @Test
    fun refreshChoosesAVoiceModelWhenNoneIsChosen() = runTest {
        val provider = FakeProvider().apply { speechModels = listOf(voiceA, voiceB) }
        val settings = FakeSettings(speechModel = null)
        val catalog = catalog(provider, settings = settings)

        catalog.refresh()

        assertEquals("voice-a", catalog.state.value.selectedSpeechId)
        assertEquals("voice-a", settings.selectedSpeechModel(FAKE_PROVIDER))
    }

    @Test
    fun refreshSwitchesAndExplainsWhenTheChosenVoiceModelIsGone() = runTest {
        val provider = FakeProvider().apply { speechModels = listOf(voiceB) }
        val catalog = catalog(provider, settings = FakeSettings(speechModel = "retired-voice"))

        catalog.refresh()

        assertEquals("voice-b", catalog.state.value.selectedSpeechId)
        assertTrue(catalog.state.value.notice.orEmpty().contains("retired-voice"))
    }

    @Test
    fun aKeyWithoutVoiceModelsKeepsTheChoiceAndStillWorksForText() = runTest {
        val provider = FakeProvider()
        val catalog = catalog(provider, settings = FakeSettings(speechModel = "voice-a"))

        catalog.refresh()

        val state = catalog.state.value
        assertTrue(state.speechModels.isEmpty())
        assertEquals("voice-a", state.selectedSpeechId)
        assertNull(state.error)
    }

    @Test
    fun selectSpeechSavesTheChoice() = runTest {
        val settings = FakeSettings()
        val catalog = catalog(FakeProvider(), settings = settings)

        catalog.selectSpeech("voice-b")

        assertEquals("voice-b", catalog.state.value.selectedSpeechId)
        assertEquals("voice-b", settings.selectedSpeechModel(FAKE_PROVIDER))
        assertEquals("test-model", settings.selectedModel(FAKE_PROVIDER), "the text model is not touched")
    }

    @Test
    fun restoreSplitsTheCachedList() = runTest {
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a, voiceA) }
        val catalog = catalog(FakeProvider(), settings = FakeSettings(speechModel = "voice-a"), cache = cache)

        catalog.restore()

        assertEquals(listOf(a), catalog.state.value.models)
        assertEquals(listOf(voiceA), catalog.state.value.speechModels)
        assertEquals(voiceA, catalog.state.value.selectedSpeech)
    }

    @Test
    fun theVoiceListAndTheDefaultVoiceComeFromTheProvider() = runTest {
        val catalog = catalog(FakeProvider())

        catalog.restore()

        assertEquals(listOf("Voice A", "Voice B"), catalog.state.value.voices)
        assertEquals("Voice A", catalog.state.value.selectedVoice)
    }

    @Test
    fun selectVoiceSavesTheChoiceAndRestoreKeepsIt() = runTest {
        val settings = FakeSettings()
        val first = catalog(FakeProvider(), settings = settings)

        first.selectVoice("Voice B")
        val second = catalog(FakeProvider(), settings = settings)
        second.restore()

        assertEquals("Voice B", first.state.value.selectedVoice)
        assertEquals("Voice B", second.state.value.selectedVoice)
    }
}
