package dev.openlingo.app.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import dev.openlingo.shared.voice.AudioClip
import dev.openlingo.shared.voice.SpeechException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val SLOW_SPEED = 0.7f

/** AudioPlayer plays a PCM clip and returns when it has finished. Cancelling the call stops the sound. */
class AudioPlayer {
    suspend fun play(clip: AudioClip, slow: Boolean) {
        val frames = clip.pcm.size / 2
        if (frames == 0) return

        // the end marker should always fire, but a stuck track must not hang the screen
        val speed = if (slow) SLOW_SPEED else 1f
        val limitMs = (frames * 1000L / clip.sampleRate / speed).toLong() + 3_000

        withTimeoutOrNull(limitMs) {
            suspendCancellableCoroutine { cont ->
                val track = try {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(clip.sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(clip.pcm.size)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                } catch (e: UnsupportedOperationException) {
                    throw SpeechException("This phone could not play the audio.", e)
                } catch (e: IllegalArgumentException) {
                    throw SpeechException("This phone could not play the audio.", e)
                }

                cont.invokeOnCancellation {
                    runCatching { track.stop() }
                    track.release()
                }

                track.write(clip.pcm, 0, clip.pcm.size)
                if (slow) {
                    try {
                        track.playbackParams = PlaybackParams().setSpeed(SLOW_SPEED).setPitch(1f)
                    } catch (e: IllegalArgumentException) {
                        // some devices refuse the speed change, so the clip plays at normal speed
                    }
                }
                track.setNotificationMarkerPosition(frames)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack) {
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onPeriodicNotification(t: AudioTrack) = Unit
                })
                track.play()
            }
        }
    }
}
