package dev.openlingo.shared.ai

import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore

/** GeminiSession calls Gemini with the user's saved key and selected model. */
class GeminiSession(
    private val client: GeminiClient,
    private val keys: ApiKeyStore,
    private val settings: SettingsStore,
) {
    suspend fun generateJson(systemInstruction: String, prompt: String): String {
        val key = keys.get()
            ?: throw GeminiException(GeminiFailure.MissingKey, "Add your Gemini API key in Settings first.")
        return client.generateJson(key, settings.selectedModel(), systemInstruction, prompt)
    }
}
