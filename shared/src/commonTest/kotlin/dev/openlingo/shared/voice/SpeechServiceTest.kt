package dev.openlingo.shared.voice

import dev.openlingo.shared.FAKE_PROVIDER
import dev.openlingo.shared.FakeAudioCache
import dev.openlingo.shared.FakeKeyStore
import dev.openlingo.shared.FakeModelCache
import dev.openlingo.shared.FakeProvider
import dev.openlingo.shared.FakeSettings
import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiFailure
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.ai.AiProviders
import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.ModelKind
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SpeechServiceTest {
    private fun service(
        provider: FakeProvider,
        keys: ApiKeyStore = FakeKeyStore(),
        settings: SettingsStore = FakeSettings(),
        audio: FakeAudioCache = FakeAudioCache(),
    ): SpeechService {
        val providers = AiProviders(listOf(provider))
        return SpeechService(providers, keys, settings, ModelCatalog(providers, keys, settings, FakeModelCache()), audio)
    }

    @Test
    fun synthesizesWithTheChosenVoiceModelAndCachesTheClip() = runTest {
        val provider = FakeProvider()
        val audio = FakeAudioCache()

        val clip = service(provider, audio = audio).clip("Jsem doma.")

        assertSame(provider.clip, clip)
        assertEquals(listOf("test-voice/Voice A:Jsem doma."), provider.spoken)
        assertSame(clip, audio.clips["$FAKE_PROVIDER|test-voice|Voice A|Jsem doma."])
    }

    @Test
    fun aSavedClipPlaysWithoutTheProviderOrAKey() = runTest {
        val provider = FakeProvider()
        val audio = FakeAudioCache()
        val saved = AudioClip(byteArrayOf(9, 9), 24_000)
        audio.clips["$FAKE_PROVIDER|test-voice|Voice A|Dobrý den"] = saved

        val clip = service(provider, keys = FakeKeyStore(key = null), audio = audio).clip("Dobrý den")

        assertSame(saved, clip)
        assertTrue(provider.spoken.isEmpty())
    }

    @Test
    fun anotherVoiceModelDoesNotReuseAnOldClip() = runTest {
        val provider = FakeProvider()
        val audio = FakeAudioCache()
        audio.clips["$FAKE_PROVIDER|old-voice|Voice A|Dobrý den"] = AudioClip(byteArrayOf(9, 9), 24_000)

        service(provider, audio = audio).clip("Dobrý den")

        assertEquals(1, provider.spoken.size)
    }

    @Test
    fun withoutAKeyItFailsWithMissingKey() = runTest {
        val e = assertFailsWith<AiException> { service(FakeProvider(), keys = FakeKeyStore(key = null)).clip("Ahoj") }

        assertEquals(AiFailure.MissingKey, e.reason)
    }

    @Test
    fun loadsTheVoiceListWhenNoVoiceModelIsChosenYet() = runTest {
        val provider = FakeProvider().apply { speechModels = listOf(AiModel("voice-a", "Voice A", ModelKind.SPEECH)) }

        service(provider, settings = FakeSettings(speechModel = null)).clip("Ahoj")

        assertEquals(listOf("voice-a/Voice A:Ahoj"), provider.spoken)
    }

    @Test
    fun failsClearlyWhenTheKeyHasNoVoiceModel() = runTest {
        val e = assertFailsWith<AiException> {
            service(FakeProvider(), settings = FakeSettings(speechModel = null)).clip("Ahoj")
        }

        assertEquals(AiFailure.ModelUnavailable, e.reason)
    }

    @Test
    fun aProviderFailureIsNotCached() = runTest {
        val provider = FakeProvider().apply { synthFailure = AiException(AiFailure.QuotaExceeded, "Quota.") }
        val audio = FakeAudioCache()

        assertFailsWith<AiException> { service(provider, audio = audio).clip("Ahoj") }

        assertTrue(audio.clips.isEmpty())
    }

    @Test
    fun speaksInTheVoiceTheLearnerChose() = runTest {
        val provider = FakeProvider()
        val settings = FakeSettings().apply { setSelectedVoice(FAKE_PROVIDER, "Voice B") }

        service(provider, settings = settings).clip("Ahoj")

        assertEquals(listOf("test-voice/Voice B:Ahoj"), provider.spoken)
    }

    @Test
    fun aPreviewVoiceBeatsTheChosenOneWithoutChangingIt() = runTest {
        val provider = FakeProvider()
        val settings = FakeSettings().apply { setSelectedVoice(FAKE_PROVIDER, "Voice B") }

        service(provider, settings = settings).clip("Ahoj", voice = "Voice A")

        assertEquals(listOf("test-voice/Voice A:Ahoj"), provider.spoken)
        assertEquals("Voice B", settings.selectedVoice(FAKE_PROVIDER))
    }

    @Test
    fun eachVoiceHasItsOwnSavedClip() = runTest {
        val provider = FakeProvider()
        val audio = FakeAudioCache()
        val service = service(provider, audio = audio)

        service.clip("Ahoj", voice = "Voice A")
        service.clip("Ahoj", voice = "Voice B")
        service.clip("Ahoj", voice = "Voice A")

        assertEquals(2, provider.spoken.size, "the third call plays the saved clip of Voice A")
        assertEquals(2, audio.clips.size)
    }
}
