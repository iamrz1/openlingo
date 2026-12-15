package dev.openlingo.app.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import dev.openlingo.shared.sound.SoundEffect
import dev.openlingo.shared.sound.SoundOutput
import dev.openlingo.shared.sound.SoundSynth
import dev.openlingo.shared.sound.Wav
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private const val LEFT_RIGHT_VOLUME = 1f

/**
 * SoundPoolOutput plays the sound effects through [SoundPool], which is made for short sounds that must start at once.
 * The sounds are made by [SoundSynth] and saved as small WAV files in the cache, because SoundPool loads from files.
 * They play on the media volume, like the voice, and take no audio focus, so music keeps playing underneath.
 */
class SoundPoolOutput(context: Context) : SoundOutput {
    private val dir = File(context.cacheDir, "sound-effects")
    private val ids = ConcurrentHashMap<SoundEffect, Int>()
    private val ready = ConcurrentHashMap.newKeySet<Int>()

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
        .also { pool ->
            pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready += id }
        }

    /** prepare makes the sounds and loads them. Call it once when the app starts. Until then play does nothing. */
    suspend fun prepare() = withContext(Dispatchers.Default) {
        dir.mkdirs()
        for (effect in SoundEffect.entries) {
            val file = File(dir, "${effect.name.lowercase()}.wav")
            val wav = Wav.encode(SoundSynth.render(effect))
            // the file is only written when it differs, so a change to a note shows up and a normal start writes nothing
            if (!file.exists() || !file.readBytes().contentEquals(wav)) file.writeBytes(wav)
            ids[effect] = pool.load(file.absolutePath, 1)
        }
    }

    override fun play(effect: SoundEffect, rate: Float) {
        val id = ids[effect] ?: return
        if (id !in ready) return
        // SoundPool accepts 0.5 to 2, which is an octave down to an octave up
        pool.play(id, LEFT_RIGHT_VOLUME, LEFT_RIGHT_VOLUME, 1, 0, rate.coerceIn(0.5f, 2f))
    }
}
