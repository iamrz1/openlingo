package dev.openlingo.shared.voice

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiFailure
import dev.openlingo.shared.ai.AiProviders
import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.AudioCache
import dev.openlingo.shared.storage.SettingsStore

/** SpeechService turns text into audio with the selected provider's voice model and caches every clip. */
class SpeechService(
    private val providers: AiProviders,
    private val keys: ApiKeyStore,
    private val settings: SettingsStore,
    private val catalog: ModelCatalog,
    private val cache: AudioCache,
) {
    /**
     * clip returns the audio for the text, in the learner's chosen voice or in [voice] if it is given.
     * Throws [AiException] if the AI voice is not available.
     */
    suspend fun clip(text: String, voice: String? = null): AudioClip {
        val provider = providers.get(settings.selectedProvider())
        if (!provider.supportsSpeech) throw AiException(AiFailure.ModelUnavailable, "${provider.name} cannot speak.")
        val chosenVoice = voice ?: settings.selectedVoice(provider.id) ?: provider.defaultVoice

        // a saved clip plays without a key or a connection
        settings.selectedSpeechModel(provider.id)?.let { model ->
            cache.get(cacheKey(provider.id, model, chosenVoice, text))?.let { return it }
        }

        val key = keys.get(provider.id)
            ?: throw AiException(AiFailure.MissingKey, "Add your ${provider.name} API key in Settings first.")
        val model = catalog.resolveSpeechModelId()
        val clip = provider.synthesize(key, model, chosenVoice, text)
        cache.put(cacheKey(provider.id, model, chosenVoice, text), clip)
        return clip
    }

    // the model and the voice are part of the key, so another voice never plays a clip made by an old one
    private fun cacheKey(providerId: String, model: String, voice: String?, text: String) = "$providerId|$model|$voice|$text"
}
