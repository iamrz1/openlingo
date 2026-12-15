package dev.openlingo.shared.sound

import dev.openlingo.shared.voice.AudioClip

/** Wav wraps a clip in a WAV header, which is the form Android's SoundPool loads from a file. */
object Wav {
    private const val HEADER_SIZE = 44

    fun encode(clip: AudioClip): ByteArray {
        val dataSize = clip.pcm.size
        val out = ByteArray(HEADER_SIZE + dataSize)
        var at = 0

        fun text(value: String) {
            value.forEach { out[at++] = it.code.toByte() }
        }

        fun int(value: Int, bytes: Int) {
            for (i in 0 until bytes) out[at++] = ((value shr (8 * i)) and 0xFF).toByte()
        }

        text("RIFF")
        int(36 + dataSize, 4)
        text("WAVE")
        text("fmt ")
        int(16, 4) // size of the format block
        int(1, 2) // plain PCM
        int(1, 2) // mono
        int(clip.sampleRate, 4)
        int(clip.sampleRate * 2, 4) // bytes per second
        int(2, 2) // bytes per frame
        int(16, 2) // bits per sample
        text("data")
        int(dataSize, 4)
        clip.pcm.copyInto(out, HEADER_SIZE)
        return out
    }
}
