package dev.openlingo.shared.voice

const val CZECH = "cs-CZ"

/** SpeechSynthesizer speaks text aloud. Phase 2 backs it with Gemini TTS. */
interface SpeechSynthesizer {
    suspend fun speak(text: String, languageTag: String = CZECH)
}

/** SpeechRecognizer listens to the microphone and returns the transcript, or null if nothing was heard. */
interface SpeechRecognizer {
    suspend fun listen(languageTag: String = CZECH): String?
}

object NoOpSpeechSynthesizer : SpeechSynthesizer {
    override suspend fun speak(text: String, languageTag: String) = Unit
}

object NoOpSpeechRecognizer : SpeechRecognizer {
    override suspend fun listen(languageTag: String): String? = null
}
