package dev.openlingo.app.voice

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.voice.SpeakResult
import dev.openlingo.shared.voice.SpeechException
import dev.openlingo.shared.voice.SpeechService
import dev.openlingo.shared.voice.SpeechSynthesizer
import dev.openlingo.shared.voice.VOICE_PREVIEW_TEXT
import dev.openlingo.shared.voice.VoiceSource

/**
 * AndroidSpeechSynthesizer speaks with the AI voice and falls back to the phone's voice when the AI voice
 * cannot be used, e.g. without a key, without a connection or when the quota is used up.
 */
class AndroidSpeechSynthesizer(
    private val speech: SpeechService,
    private val player: AudioPlayer,
    private val device: DeviceSpeaker,
) : SpeechSynthesizer {
    override suspend fun speak(text: String, slow: Boolean, languageTag: String): SpeakResult {
        val aiProblem = try {
            player.play(speech.clip(text), slow)
            return SpeakResult(VoiceSource.AI)
        } catch (e: AiException) {
            e.message.orEmpty()
        }

        try {
            device.speak(text, slow, languageTag)
        } catch (e: SpeechException) {
            throw SpeechException("$aiProblem ${e.message}".trim(), e)
        }
        return SpeakResult(VoiceSource.DEVICE, "Played with the phone's voice. $aiProblem".trim())
    }

    override suspend fun previewVoice(voice: String) {
        try {
            player.play(speech.clip(VOICE_PREVIEW_TEXT, voice), slow = false)
        } catch (e: AiException) {
            throw SpeechException(e.message.orEmpty(), e)
        }
    }
}
