package dev.openlingo.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer as PlatformRecognizer
import dev.openlingo.shared.voice.SpeechException
import dev.openlingo.shared.voice.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** AndroidSpeechRecognizer listens with the phone's speech recognizer. The caller needs the microphone permission. */
class AndroidSpeechRecognizer(private val context: Context) : SpeechRecognizer {
    override fun isAvailable(): Boolean = PlatformRecognizer.isRecognitionAvailable(context)

    // the platform recognizer must be created and used on the main thread
    override suspend fun listen(languageTag: String): String? = withContext(Dispatchers.Main.immediate) {
        if (!isAvailable()) throw SpeechException("This phone has no speech recognition. Type your answer instead.")

        suspendCancellableCoroutine { cont ->
            val recognizer = PlatformRecognizer.createSpeechRecognizer(context)

            fun finish(block: () -> Unit) {
                if (!cont.isActive) return
                recognizer.destroy()
                block()
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) = finish {
                    cont.resume(results?.getStringArrayList(PlatformRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                }

                override fun onError(error: Int) = finish {
                    when (error) {
                        // nothing was said, or nothing could be made out of it
                        PlatformRecognizer.ERROR_NO_MATCH, PlatformRecognizer.ERROR_SPEECH_TIMEOUT -> cont.resume(null)
                        PlatformRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            cont.resumeWithException(SpeechException("Allow the microphone to speak your answers."))
                        PlatformRecognizer.ERROR_NETWORK, PlatformRecognizer.ERROR_NETWORK_TIMEOUT ->
                            cont.resumeWithException(SpeechException("Speech recognition needs a connection. Type your answer instead."))
                        else -> cont.resumeWithException(SpeechException("Speech recognition failed (code $error). Type your answer instead."))
                    }
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            cont.invokeOnCancellation {
                // cancellation can come from any thread
                android.os.Handler(context.mainLooper).post {
                    recognizer.cancel()
                    recognizer.destroy()
                }
            }

            recognizer.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1),
            )
        }
    }
}
