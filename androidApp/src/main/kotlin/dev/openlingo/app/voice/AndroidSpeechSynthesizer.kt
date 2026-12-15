package dev.openlingo.app.voice

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.storage.SettingsStore
import dev.openlingo.shared.voice.SpeakResult
import dev.openlingo.shared.voice.SpeechException
import dev.openlingo.shared.voice.SpeechRouter
import dev.openlingo.shared.voice.SpeechService
import dev.openlingo.shared.voice.SpeechSynthesizer
import dev.openlingo.shared.voice.Speaker
import dev.openlingo.shared.voice.VOICE_PREVIEW_TEXT

/**
 * AndroidSpeechSynthesizer speaks with the phone's voice, or with the AI voice when the learner turned it on in
 * Settings. The AI voice falls back to the phone's voice when it cannot be used, e.g. without a key, without a
 * connection or when the quota is used up. See [SpeechRouter].
 */
class AndroidSpeechSynthesizer(
    settings: SettingsStore,
    private val speech: SpeechService,
    private val player: AudioPlayer,
    device: DeviceSpeaker,
) : SpeechSynthesizer {
    private val router = SpeechRouter(
        aiVoiceEnabled = settings::aiVoiceEnabled,
        ai = Speaker { text, slow, _ -> player.play(speech.clip(text), slow) },
        device = Speaker(device::speak),
    )

    override suspend fun speak(text: String, slow: Boolean, languageTag: String): SpeakResult =
        router.speak(text, slow, languageTag)

    // a preview is a tap on one voice, so it uses the AI voice whether or not lessons do
    override suspend fun previewVoice(voice: String) {
        try {
            player.play(speech.clip(VOICE_PREVIEW_TEXT, voice), slow = false)
        } catch (e: AiException) {
            throw SpeechException(e.message.orEmpty(), e)
        }
    }
}
