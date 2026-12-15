package dev.openlingo.shared.voice

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeechRouterTest {
    private class Recorder(var failure: Exception? = null) : Speaker {
        val spoken = mutableListOf<String>()
        override suspend fun speak(text: String, slow: Boolean, languageTag: String) {
            spoken += text
            failure?.let { throw it }
        }
    }

    private val ai = Recorder()
    private val device = Recorder()
    private var aiOn = false
    private val router = SpeechRouter({ aiOn }, ai, device)

    @Test
    fun usesThePhonesVoiceWhenTheAiVoiceIsOff() = runTest {
        val result = router.speak("Dobrý den", slow = false, languageTag = CZECH)

        assertEquals(VoiceSource.DEVICE, result.source)
        assertNull(result.note, "nothing is wrong, so there is nothing to explain")
        assertEquals(listOf("Dobrý den"), device.spoken)
        assertTrue(ai.spoken.isEmpty(), "no AI call, so no credits are spent")
    }

    @Test
    fun usesTheAiVoiceWhenItIsOn() = runTest {
        aiOn = true

        val result = router.speak("Dobrý den", slow = false, languageTag = CZECH)

        assertEquals(VoiceSource.AI, result.source)
        assertEquals(listOf("Dobrý den"), ai.spoken)
        assertTrue(device.spoken.isEmpty())
    }

    @Test
    fun theSwitchIsReadOnEverySpeak() = runTest {
        router.speak("a", false, CZECH)
        aiOn = true
        router.speak("b", false, CZECH)
        aiOn = false
        router.speak("c", false, CZECH)

        assertEquals(listOf("a", "c"), device.spoken)
        assertEquals(listOf("b"), ai.spoken)
    }

    @Test
    fun thePhonesVoiceCoversForAnAiVoiceThatFailsAndSaysWhy() = runTest {
        aiOn = true
        ai.failure = AiException(AiFailure.QuotaExceeded, "The quota is used up.")

        val result = router.speak("Dobrý den", slow = true, languageTag = CZECH)

        assertEquals(VoiceSource.DEVICE, result.source)
        assertEquals("Played with the phone's voice. The quota is used up.", result.note)
        assertEquals(listOf("Dobrý den"), device.spoken)
    }

    @Test
    fun whenNoVoiceWorksTheMessageHasBothProblems() = runTest {
        aiOn = true
        ai.failure = AiException(AiFailure.Offline, "No connection.")
        device.failure = SpeechException("The phone has no Czech voice.")

        val e = assertFailsWith<SpeechException> { router.speak("x", false, CZECH) }

        assertEquals("No connection. The phone has no Czech voice.", e.message)
    }

    @Test
    fun withTheAiVoiceOffAFailingPhoneVoicePointsToTheSwitch() = runTest {
        device.failure = SpeechException("The phone has no Czech voice.")

        val e = assertFailsWith<SpeechException> { router.speak("x", false, CZECH) }

        assertEquals("The phone has no Czech voice. You can also turn on the AI voice in Settings.", e.message)
        assertTrue(ai.spoken.isEmpty())
    }

    @Test
    fun cancellingStopsEitherVoiceWithoutFallingBack() = runTest {
        aiOn = true
        ai.failure = kotlinx.coroutines.CancellationException("stopped")

        assertFailsWith<kotlinx.coroutines.CancellationException> { router.speak("x", false, CZECH) }

        assertTrue(device.spoken.isEmpty())
    }
}
