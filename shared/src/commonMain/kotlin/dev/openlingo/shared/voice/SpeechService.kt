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
    /** clip returns the audio for the text. Throws [AiException] if the AI voice is not available. */
    suspend fun clip(text: String): AudioClip {
        val provider = providers.get(settings.selectedProvider())
        if (!provider.supportsSpeech) throw AiException(AiFailure.ModelUnavailable, "${provider.name} cannot speak.")

        // a saved clip plays without a key or a connection
        settings.selectedSpeechModel(provider.id)?.let { model ->
            cache.get(cacheKey(provider.id, model, text))?.let { return it }
        }

        val key = keys.get(provider.id)
            ?: throw AiException(AiFailure.MissingKey, "Add your ${provider.name} API key in Settings first.")
        val model = catalog.resolveSpeechModelId()
        val clip = provider.synthesize(key, model, text)
        cache.put(cacheKey(provider.id, model, text), clip)
        return clip
    }

    // the voice is part of the provider, so a new voice model never plays a clip made by an old one
    private fun cacheKey(providerId: String, model: String, text: String) = "$providerId|$model|$text"
}
