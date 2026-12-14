package dev.openlingo.shared.voice

const val CZECH = "cs-CZ"

/** AudioClip is mono 16-bit signed little-endian PCM. */
class AudioClip(val pcm: ByteArray, val sampleRate: Int)

/** SpeechException carries a message that is fit to show to the user. */
class SpeechException(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class VoiceSource {
    /** The selected AI provider's voice model. */
    AI,

    /** The phone's own text-to-speech engine, used when the AI voice is not available. */
    DEVICE,
}

/** SpeakResult says which voice was used and, if it was not the preferred one, why. */
data class SpeakResult(val source: VoiceSource, val note: String? = null)

/** VOICE_PREVIEW_TEXT is what a voice says when the learner previews it. It is Czech, so it shows how Czech sounds in that voice. */
const val VOICE_PREVIEW_TEXT = "Dobrý den, jak se máte?"

interface SpeechSynthesizer {
    /**
     * speak reads the text aloud and returns when it has finished. Cancelling the call stops the audio.
     * Throws [SpeechException] if no voice could speak it.
     */
    suspend fun speak(text: String, slow: Boolean = false, languageTag: String = CZECH): SpeakResult

    /**
     * previewVoice says [VOICE_PREVIEW_TEXT] in the given AI voice, whichever voice is chosen.
     * There is no fallback: a preview of the phone's voice would not say anything about the AI voice.
     * Throws [SpeechException] if the voice could not be played.
     */
    suspend fun previewVoice(voice: String)
}

interface SpeechRecognizer {
    /** isAvailable tells whether this phone has a speech recognizer. */
    fun isAvailable(): Boolean

    /**
     * listen records until the user stops talking and returns the transcript, or null if nothing was understood.
     * Throws [SpeechException] if listening is not possible, e.g. without the microphone permission.
     */
    suspend fun listen(languageTag: String = CZECH): String?
}
