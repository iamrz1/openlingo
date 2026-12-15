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
        val rates = mutableListOf<Float>()
        override fun play(effect: SoundEffect, rate: Float) {
            played += effect
            rates += rate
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

    @Test
    fun aRaisedSoundPlaysFasterAndAPlainOneAtNormalSpeed() {
        sounds.play(SoundEffect.CORRECT)
        sounds.play(SoundCue(SoundEffect.CORRECT, semitones = 12))

        assertEquals(listOf(1f, 2f), output.rates.map { Math.round(it * 100) / 100f })
    }

    @Test
    fun aRaisedSoundIsSilentWhenTheSwitchIsOff() = runTest {
        sounds.setEnabled(false)

        sounds.play(SoundCue(SoundEffect.CORRECT, semitones = 7))

        assertTrue(output.played.isEmpty())
    }
}
