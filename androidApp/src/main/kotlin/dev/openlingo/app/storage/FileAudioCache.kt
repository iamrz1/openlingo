package dev.openlingo.app.storage

import android.content.Context
import dev.openlingo.shared.storage.AudioCache
import dev.openlingo.shared.voice.AudioClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * FileAudioCache keeps each clip as a file in the app's cache directory: a 4 byte sample rate, then the PCM.
 * Android may clear the cache directory when space runs low, which only means the clip is fetched again.
 */
class FileAudioCache(context: Context) : AudioCache {
    private val dir = File(context.cacheDir, "audio")

    override suspend fun get(key: String): AudioClip? = withContext(Dispatchers.IO) {
        val file = fileFor(key)
        if (!file.exists()) return@withContext null
        val bytes = file.readBytes()
        if (bytes.size <= HEADER) return@withContext null
        val rate = ByteBuffer.wrap(bytes, 0, HEADER).order(ByteOrder.LITTLE_ENDIAN).int
        AudioClip(bytes.copyOfRange(HEADER, bytes.size), rate)
    }

    override suspend fun put(key: String, clip: AudioClip) {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val header = ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN).putInt(clip.sampleRate).array()
            val target = fileFor(key)
            // write to a temp file first so a crash cannot leave a half-written clip behind
            val temp = File(dir, target.name + ".tmp")
            temp.writeBytes(header + clip.pcm)
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
            }
        }
    }

    private fun fileFor(key: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(dir, hash.joinToString("") { "%02x".format(it) } + ".pcm")
    }

    private companion object {
        const val HEADER = 4
    }
}
