package dev.openlingo.shared.ai

import dev.openlingo.shared.voice.AudioClip

private const val DEFAULT_SAMPLE_RATE = 24_000

/**
 * parseAudio turns the audio bytes of a speech reply into PCM. A reply is either a WAV file or raw PCM,
 * depending on the model and whether it streamed, so both are accepted. Raw PCM takes its sample rate from
 * the mime type (e.g. `audio/L16;rate=24000`) and defaults to 24 kHz.
 */
fun parseAudio(bytes: ByteArray, mimeType: String? = null): AudioClip {
    if (bytes.size >= 12 && bytes.ascii(0, 4) == "RIFF" && bytes.ascii(8, 4) == "WAVE") return parseWav(bytes)
    if (bytes.size < 2) throw malformed("The voice reply had no audio.")
    val rate = Regex("rate=(\\d+)").find(mimeType.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: DEFAULT_SAMPLE_RATE
    return AudioClip(bytes, rate)
}

private fun parseWav(bytes: ByteArray): AudioClip {
    var rate = 0
    var channels = 0
    var bits = 0
    var pos = 12
    while (pos + 8 <= bytes.size) {
        val id = bytes.ascii(pos, 4)
        val declared = bytes.le32(pos + 4)
        val body = pos + 8
        if (id == "fmt " && body + 16 <= bytes.size) {
            channels = bytes.le16(body + 2)
            rate = bytes.le32(body + 4).toInt()
            bits = bytes.le16(body + 14)
        }
        if (id == "data") {
            if (rate <= 0) throw malformed("The voice reply had no audio format.")
            if (channels != 1 || bits != 16) throw malformed("The voice reply used an audio format the app cannot play.")
            // a streamed file can declare a size of 0xFFFFFFFF or more than it holds, so take what is there
            val end = if (body + declared > bytes.size) bytes.size else (body + declared).toInt()
            return AudioClip(bytes.copyOfRange(body, end), rate)
        }
        // chunks are padded to an even size
        val next = body + declared + (declared and 1L)
        if (next > bytes.size) break
        pos = next.toInt()
    }
    throw malformed("The voice reply had no audio.")
}

private fun malformed(message: String) = AiException(AiFailure.MalformedResponse, message)

private fun ByteArray.ascii(offset: Int, length: Int): String =
    CharArray(length) { (this[offset + it].toInt() and 0xFF).toChar() }.concatToString()

private fun ByteArray.le16(offset: Int): Int = (this[offset].toInt() and 0xFF) or ((this[offset + 1].toInt() and 0xFF) shl 8)

private fun ByteArray.le32(offset: Int): Long =
    le16(offset).toLong() or (le16(offset + 2).toLong() shl 16)
