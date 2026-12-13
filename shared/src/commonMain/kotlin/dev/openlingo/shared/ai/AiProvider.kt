package dev.openlingo.shared.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiModel(val id: String, val label: String)

/** KeyHelp tells the user where to get an API key and how. The settings screen renders it as is. */
data class KeyHelp(val consoleUrl: String, val steps: List<String>)

/**
 * AiProvider is one AI service the user can bring a key for. The app only talks to this interface,
 * so adding a service means adding an implementation and listing it in [AiProviders].
 */
interface AiProvider {
    val id: String
    val name: String
    val keyHelp: KeyHelp

    /** validateKey throws [AiException] if the key is rejected. It must not cost anything. */
    suspend fun validateKey(apiKey: String)

    /** listModels returns the models this key can use for text generation, as the service reports them now. */
    suspend fun listModels(apiKey: String): List<AiModel>

    /** generateJson returns the JSON text the model wrote for the prompt. */
    suspend fun generateJson(apiKey: String, modelId: String, systemInstruction: String, prompt: String): String

    /** defaultModel picks the model to use until the user chooses one, or null if the list is empty. */
    fun defaultModel(models: List<AiModel>): AiModel?
}

class AiProviders(val all: List<AiProvider>) {
    init {
        require(all.isNotEmpty()) { "at least one provider is needed" }
    }

    /** get returns the provider with the given id, or the first one if the id is unknown or null. */
    fun get(id: String?): AiProvider = all.firstOrNull { it.id == id } ?: all.first()
}
