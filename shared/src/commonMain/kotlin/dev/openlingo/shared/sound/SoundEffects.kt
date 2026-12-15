package dev.openlingo.shared.sound

import dev.openlingo.shared.storage.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** SoundOutput plays a sound effect on the platform. A sound that is not ready yet is skipped. */
interface SoundOutput {
    /** play starts the sound. [rate] 1 is the normal pitch and speed, 2 is an octave up and twice as fast. */
    fun play(effect: SoundEffect, rate: Float = 1f)
}

/**
 * SoundEffects plays the sounds of the app if the learner has them on. The switch is on until the learner turns it off,
 * and it is in memory so a sound never waits for the settings to be read.
 */
class SoundEffects(private val output: SoundOutput, private val settings: SettingsStore) {
    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    /** restore reads the saved switch. Call it once when the app starts. */
    suspend fun restore() {
        _enabled.value = settings.soundEffectsEnabled()
    }

    suspend fun setEnabled(on: Boolean) {
        _enabled.value = on
        settings.setSoundEffectsEnabled(on)
    }

    fun play(effect: SoundEffect) = play(SoundCue(effect))

    fun play(cue: SoundCue) {
        if (_enabled.value) output.play(cue.effect, cue.rate)
    }
}
