package dev.openlingo.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dev.openlingo.shared.voice.SpeechException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** DeviceSpeaker reads text with the phone's own text-to-speech engine. It needs no key and works offline. */
class DeviceSpeaker(private val context: Context) {
    private var engine: TextToSpeech? = null

    suspend fun speak(text: String, slow: Boolean, languageTag: String) {
        withContext(Dispatchers.Main) {
            val tts = ready(Locale.forLanguageTag(languageTag))
            tts.setSpeechRate(if (slow) 0.7f else 1f)
            suspendCancellableCoroutine { cont ->
                val id = UUID.randomUUID().toString()
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String) = Unit

                    override fun onDone(utteranceId: String) {
                        if (utteranceId == id && cont.isActive) cont.resume(Unit)
                    }

                    @Deprecated("Replaced by onError(String, Int)")
                    override fun onError(utteranceId: String) {
                        if (utteranceId == id && cont.isActive) cont.resumeWithException(failure())
                    }

                    override fun onError(utteranceId: String, errorCode: Int) {
                        if (utteranceId == id && cont.isActive) cont.resumeWithException(failure())
                    }
                })
                cont.invokeOnCancellation { tts.stop() }
                if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
                    cont.resumeWithException(failure())
                }
            }
        }
    }

    private fun failure() = SpeechException("The phone's voice could not read this.")

    // the engine takes a moment to start, so it is created on first use and kept
    private suspend fun ready(locale: Locale): TextToSpeech {
        val tts = engine ?: create().also { engine = it }
        when (tts.setLanguage(locale)) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED ->
                throw SpeechException("The phone has no Czech voice. Install one in the phone's text-to-speech settings.")
        }
        return tts
    }

    private suspend fun create(): TextToSpeech = suspendCancellableCoroutine { cont ->
        var created: TextToSpeech? = null
        created = TextToSpeech(context) { status ->
            val tts = created
            when {
                status == TextToSpeech.SUCCESS && tts != null -> cont.resume(tts)
                else -> {
                    tts?.shutdown()
                    cont.resumeWithException(SpeechException("The phone has no text-to-speech engine."))
                }
            }
        }
        cont.invokeOnCancellation { created?.shutdown() }
    }
}
