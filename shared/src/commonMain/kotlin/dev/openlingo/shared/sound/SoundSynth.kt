package dev.openlingo.shared.sound

import dev.openlingo.shared.voice.AudioClip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val ATTACK_MS = 6
private const val QUIET = 1e-4

/**
 * SoundSynth turns the tones of a sound into audio. The sounds are made, not recorded, so there are no audio
 * files to license and a change to a note is a change to a number. The result is always the same for the same tones.
 */
object SoundSynth {
    fun render(effect: SoundEffect): AudioClip = render(SoundDesign.tones(effect))

    fun render(tones: List<Tone>, sampleRate: Int = SoundDesign.SAMPLE_RATE): AudioClip {
        val lengthMs = tones.maxOf { it.endMs }
        // a few frames of silence at the end, so the last sample is not cut mid-fade
        val frames = ceil(lengthMs * sampleRate / 1000.0).toInt() + 8
        val mix = DoubleArray(frames)
        tones.forEach { addTone(mix, it, sampleRate) }

        val pcm = ByteArray(frames * 2)
        for (i in 0 until frames) {
            val sample = (mix[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).roundToInt()
            pcm[2 * i] = (sample and 0xFF).toByte()
            pcm[2 * i + 1] = ((sample shr 8) and 0xFF).toByte()
        }
        return AudioClip(pcm, sampleRate)
    }

    // each tone fades in over a few milliseconds and out exponentially, so it starts and ends without a click
    private fun addTone(mix: DoubleArray, tone: Tone, sampleRate: Int) {
        val startSec = tone.startMs / 1000.0
        val holdSec = tone.holdMs / 1000.0
        val releaseSec = tone.releaseMs / 1000.0
        val attackSec = ATTACK_MS / 1000.0
        val first = (startSec * sampleRate).toInt()
        var phase = 0.0

        for (i in first until mix.size) {
            val t = i.toDouble() / sampleRate - startSec
            if (t < 0) continue
            if (t > holdSec + releaseSec) break

            val gain = when {
                t < attackSec -> QUIET * (tone.level / QUIET).pow(t / attackSec)
                t <= holdSec -> tone.level
                else -> tone.level * (QUIET / tone.level).pow((t - holdSec) / releaseSec)
            }
            var hz = tone.hz
            tone.glideToHz?.let { hz = tone.hz * (it / tone.hz).pow(minOf(1.0, t / (holdSec + releaseSec * 0.6))) }

            phase += hz / sampleRate
            mix[i] += gain * wave(tone.shape, phase)
        }
    }

    private fun wave(shape: Shape, phase: Double): Double {
        val p = phase - floor(phase)
        return when (shape) {
            Shape.SINE -> sin(2 * PI * p)
            // a triangle is brighter than a sine but still soft
            Shape.TRIANGLE -> 1 - 4 * abs(p - 0.5)
        }
    }
}
