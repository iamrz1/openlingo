package dev.openlingo.shared.sound

import dev.openlingo.shared.voice.AudioClip
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class WavTest {
    private val clip = AudioClip(byteArrayOf(1, 2, 3, 4, 5, 6), 24_000)
    private val wav = Wav.encode(clip)

    private fun text(from: Int) = wav.copyOfRange(from, from + 4).decodeToString()

    private fun int(from: Int) =
        (0 until 4).sumOf { (wav[from + it].toInt() and 0xFF) shl (8 * it) }

    private fun short(from: Int) = (wav[from].toInt() and 0xFF) or ((wav[from + 1].toInt() and 0xFF) shl 8)

    @Test
    fun hasTheHeaderOfMono16BitPcm() {
        assertEquals("RIFF", text(0))
        assertEquals("WAVE", text(8))
        assertEquals("fmt ", text(12))
        assertEquals(1, short(20), "plain PCM")
        assertEquals(1, short(22), "mono")
        assertEquals(24_000, int(24))
        assertEquals(48_000, int(28), "bytes per second")
        assertEquals(2, short(32), "bytes per frame")
        assertEquals(16, short(34), "bits per sample")
        assertEquals("data", text(36))
    }

    @Test
    fun sizesMatchTheAudio() {
        assertEquals(44 + 6, wav.size)
        assertEquals(6, int(40))
        assertEquals(36 + 6, int(4))
    }

    @Test
    fun carriesTheAudioUnchanged() {
        assertContentEquals(clip.pcm, wav.copyOfRange(44, wav.size))
    }
}
