package dev.openlingo.shared.ai

import dev.openlingo.shared.voice.AudioClip
import kotlinx.serialization.Serializable

enum class ModelKind {
    /** Writes text. Used for lessons, answer checks and questions. */
    TEXT,

    /** Turns text into speech. */
    SPEECH,
}

@Serializable
data class AiModel(val id: String, val label: String, val kind: ModelKind = ModelKind.TEXT)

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

    /** supportsSpeech tells whether [synthesize] works. Without it the app uses the phone's voice. */
    val supportsSpeech: Boolean get() = false

    /** voices are the voices the speech models can use, by the names the service gives them. */
    val voices: List<String> get() = emptyList()

    /** defaultVoice is used until the learner picks one. */
    val defaultVoice: String? get() = null

    /** validateKey throws [AiException] if the key is rejected. It must not cost anything. */
    suspend fun validateKey(apiKey: String)

    /**
     * listModels returns the models this key can use, as the service reports them now.
     * Text and speech models are both returned, told apart by [AiModel.kind].
     */
    suspend fun listModels(apiKey: String): List<AiModel>

    /** generateJson returns the JSON text the model wrote for the prompt. */
    suspend fun generateJson(apiKey: String, modelId: String, systemInstruction: String, prompt: String): String

    /** synthesize reads the text aloud with a [ModelKind.SPEECH] model, in [voice] or in the default voice if it is null. */
    suspend fun synthesize(apiKey: String, modelId: String, voice: String?, text: String): AudioClip =
        throw AiException(AiFailure.ModelUnavailable, "$name cannot speak.")

    /** defaultModel picks the text model to use until the user chooses one, or null if the list is empty. */
    fun defaultModel(models: List<AiModel>): AiModel?

    /** defaultSpeechModel picks the speech model to use until the user chooses one, or null if there is none. */
    fun defaultSpeechModel(models: List<AiModel>): AiModel? = null
}

class AiProviders(val all: List<AiProvider>) {
    init {
        require(all.isNotEmpty()) { "at least one provider is needed" }
    }

    /** get returns the provider with the given id, or the first one if the id is unknown or null. */
    fun get(id: String?): AiProvider = all.firstOrNull { it.id == id } ?: all.first()
}
