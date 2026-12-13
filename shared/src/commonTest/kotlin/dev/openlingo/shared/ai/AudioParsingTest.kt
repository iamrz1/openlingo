package dev.openlingo.shared.ai

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AudioParsingTest {
    private val pcm = byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0)

    private fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
    private fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())

    private fun wav(
        data: ByteArray,
        rate: Int = 24_000,
        channels: Int = 1,
        bits: Int = 16,
        dataSize: Int = data.size,
        extraChunk: Boolean = false,
    ): ByteArray {
        val fmt = le16(1) + le16(channels) + le32(rate) + le32(rate * channels * bits / 8) + le16(channels * bits / 8) + le16(bits)
        val list = if (extraChunk) "LIST".encodeToByteArray() + le32(3) + byteArrayOf(9, 9, 9, 0) else byteArrayOf()
        return "RIFF".encodeToByteArray() + le32(0) + "WAVE".encodeToByteArray() +
            "fmt ".encodeToByteArray() + le32(16) + fmt +
            list +
            "data".encodeToByteArray() + le32(dataSize) + data
    }

    @Test
    fun readsTheSampleRateAndPcmOfAWavFile() {
        val clip = parseAudio(wav(pcm, rate = 22_050))

        assertEquals(22_050, clip.sampleRate)
        assertContentEquals(pcm, clip.pcm)
    }

    @Test
    fun skipsChunksBeforeTheData() {
        val clip = parseAudio(wav(pcm, extraChunk = true))

        assertContentEquals(pcm, clip.pcm)
    }

    @Test
    fun aStreamedWavMayDeclareMoreDataThanItHolds() {
        val clip = parseAudio(wav(pcm, dataSize = -1))

        assertContentEquals(pcm, clip.pcm)
    }

    @Test
    fun rawPcmTakesItsRateFromTheMimeType() {
        val clip = parseAudio(pcm, "audio/L16;codec=pcm;rate=16000")

        assertEquals(16_000, clip.sampleRate)
        assertContentEquals(pcm, clip.pcm)
    }

    @Test
    fun rawPcmDefaultsTo24Khz() {
        assertEquals(24_000, parseAudio(pcm, null).sampleRate)
        assertEquals(24_000, parseAudio(pcm, "audio/L16").sampleRate)
    }

    @Test
    fun rejectsAudioTheAppCannotPlay() {
        val stereo = assertFailsWith<AiException> { parseAudio(wav(pcm, channels = 2)) }
        val eightBit = assertFailsWith<AiException> { parseAudio(wav(pcm, bits = 8)) }

        assertEquals(AiFailure.MalformedResponse, stereo.reason)
        assertEquals(AiFailure.MalformedResponse, eightBit.reason)
    }

    @Test
    fun rejectsEmptyAudio() {
        assertFailsWith<AiException> { parseAudio(byteArrayOf()) }
        assertFailsWith<AiException> { parseAudio("RIFF".encodeToByteArray() + le32(0) + "WAVE".encodeToByteArray()) }
    }
}
