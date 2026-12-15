package dev.openlingo.shared.voice

import dev.openlingo.shared.ai.AiException

/** Speaker says a text aloud and returns when it has finished. Cancelling the call stops the audio. */
fun interface Speaker {
    suspend fun speak(text: String, slow: Boolean, languageTag: String)
}

/**
 * SpeechRouter picks the voice for a text. The phone's own voice is the default, because it is free and works offline.
 * The AI voice is only tried when the learner turned it on, and the phone's voice still covers for it when it fails.
 */
class SpeechRouter(
    private val aiVoiceEnabled: suspend () -> Boolean,
    private val ai: Speaker,
    private val device: Speaker,
) {
    suspend fun speak(text: String, slow: Boolean, languageTag: String): SpeakResult {
        val aiOn = aiVoiceEnabled()
        var aiProblem = ""
        if (aiOn) {
            try {
                ai.speak(text, slow, languageTag)
                return SpeakResult(VoiceSource.AI)
            } catch (e: AiException) {
                aiProblem = e.message.orEmpty()
            }
        }

        try {
            device.speak(text, slow, languageTag)
        } catch (e: SpeechException) {
            val hint = if (aiOn) "" else "You can also turn on the AI voice in Settings."
            throw SpeechException(listOf(aiProblem, e.message.orEmpty(), hint).filter { it.isNotBlank() }.joinToString(" "), e)
        }
        // nothing is wrong when the AI voice is off, so there is nothing to explain
        return SpeakResult(VoiceSource.DEVICE, if (aiOn) "Played with the phone's voice. $aiProblem".trim() else null)
    }
}
