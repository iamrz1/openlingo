package dev.openlingo.shared.sound

import dev.openlingo.shared.FakeSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SoundEffectsTest {
    private class RecordingOutput : SoundOutput {
        val played = mutableListOf<SoundEffect>()
        override fun play(effect: SoundEffect) {
            played += effect
        }
    }

    private val output = RecordingOutput()
    private val settings = FakeSettings()
    private val sounds = SoundEffects(output, settings)

    @Test
    fun playsBeforeTheSettingsAreRead() {
        sounds.play(SoundEffect.CORRECT)

        assertEquals(listOf(SoundEffect.CORRECT), output.played)
    }

    @Test
    fun isOnForALearnerWhoNeverChoseAnything() = runTest {
        sounds.restore()

        assertTrue(sounds.enabled.value)
    }

    @Test
    fun staysSilentWhenTheLearnerTurnedItOff() = runTest {
        settings.soundEffects = false
        sounds.restore()

        sounds.play(SoundEffect.WRONG)

        assertFalse(sounds.enabled.value)
        assertTrue(output.played.isEmpty())
    }

    @Test
    fun theSwitchTakesEffectAtOnceAndIsSaved() = runTest {
        sounds.setEnabled(false)
        sounds.play(SoundEffect.CORRECT)
        assertTrue(output.played.isEmpty())
        assertFalse(settings.soundEffects)

        sounds.setEnabled(true)
        sounds.play(SoundEffect.CORRECT)
        assertEquals(listOf(SoundEffect.CORRECT), output.played)
        assertTrue(settings.soundEffects)
    }
}
