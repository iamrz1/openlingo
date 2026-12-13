package dev.openlingo.shared.ai

import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore

/** AiSession calls the selected provider with the user's saved key and chosen model. */
class AiSession(
    private val providers: AiProviders,
    private val keys: ApiKeyStore,
    private val settings: SettingsStore,
    private val catalog: ModelCatalog,
) {
    suspend fun generateJson(systemInstruction: String, prompt: String): String {
        val provider = providers.get(settings.selectedProvider())
        val key = keys.get(provider.id)
            ?: throw AiException(AiFailure.MissingKey, "Add your ${provider.name} API key in Settings first.")
        return provider.generateJson(key, catalog.resolveModelId(), systemInstruction, prompt)
    }
}
