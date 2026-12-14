package dev.openlingo.shared.ai

import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.ModelListCache
import dev.openlingo.shared.storage.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ModelCatalogState(
    val providerId: String = "",
    val providerName: String = "",
    val supportsSpeech: Boolean = false,
    /** models are the text models. */
    val models: List<AiModel> = emptyList(),
    val speechModels: List<AiModel> = emptyList(),
    val selectedId: String? = null,
    val selectedSpeechId: String? = null,
    /** voices are the voice names the provider offers, and [selectedVoice] is the one in use. */
    val voices: List<String> = emptyList(),
    val selectedVoice: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
) {
    /** selected is the chosen text model. It falls back to the bare id when the list is not loaded. */
    val selected: AiModel? get() = models.firstOrNull { it.id == selectedId } ?: selectedId?.let { AiModel(it, it) }

    val selectedSpeech: AiModel?
        get() = speechModels.firstOrNull { it.id == selectedSpeechId }
            ?: selectedSpeechId?.let { AiModel(it, it, ModelKind.SPEECH) }
}

/**
 * ModelCatalog holds the live model lists of the selected provider and the user's choices, one for text
 * and one for speech. Every screen that uses AI shows the same state, so a switch made on one screen
 * applies everywhere.
 */
class ModelCatalog(
    private val providers: AiProviders,
    private val keys: ApiKeyStore,
    private val settings: SettingsStore,
    private val cache: ModelListCache,
) {
    private val _state = MutableStateFlow(ModelCatalogState())
    val state: StateFlow<ModelCatalogState> = _state.asStateFlow()

    /** restore loads the saved provider, choices and last known lists without touching the network. */
    suspend fun restore() {
        val provider = currentProvider()
        val all = cache.get(provider.id).orEmpty()
        _state.value = ModelCatalogState(
            providerId = provider.id,
            providerName = provider.name,
            supportsSpeech = provider.supportsSpeech,
            models = all.filter { it.kind == ModelKind.TEXT },
            speechModels = all.filter { it.kind == ModelKind.SPEECH },
            selectedId = settings.selectedModel(provider.id),
            selectedSpeechId = settings.selectedSpeechModel(provider.id),
            voices = provider.voices,
            selectedVoice = settings.selectedVoice(provider.id) ?: provider.defaultVoice,
        )
    }

    suspend fun selectProvider(id: String) {
        settings.setSelectedProvider(id)
        restore()
    }

    suspend fun select(modelId: String) {
        settings.setSelectedModel(currentProvider().id, modelId)
        _state.update { it.copy(selectedId = modelId, notice = null) }
    }

    suspend fun selectSpeech(modelId: String) {
        settings.setSelectedSpeechModel(currentProvider().id, modelId)
        _state.update { it.copy(selectedSpeechId = modelId, notice = null) }
    }

    suspend fun selectVoice(voice: String) {
        settings.setSelectedVoice(currentProvider().id, voice)
        _state.update { it.copy(selectedVoice = voice) }
    }

    /**
     * refresh asks the provider for its current models. On failure the last known lists stay,
     * and the error is shown next to them.
     */
    suspend fun refresh() {
        val provider = currentProvider()
        val key = keys.get(provider.id)
        if (key == null) {
            _state.update { it.copy(error = "Add your ${provider.name} key in Settings to load the models.") }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        try {
            val all = provider.listModels(key)
            val text = all.filter { it.kind == ModelKind.TEXT }
            val speech = all.filter { it.kind == ModelKind.SPEECH }
            if (text.isEmpty()) {
                _state.update { it.copy(loading = false, error = "${provider.name} returned no usable models for this key.") }
                return
            }
            cache.put(provider.id, all)

            val notices = mutableListOf<String>()

            var selected = settings.selectedModel(provider.id)
            if (selected == null || text.none { it.id == selected }) {
                provider.defaultModel(text)?.let { fallback ->
                    if (selected != null) notices += "$selected is no longer available. Switched to ${fallback.label}."
                    selected = fallback.id
                    settings.setSelectedModel(provider.id, fallback.id)
                }
            }

            var selectedSpeech = settings.selectedSpeechModel(provider.id)
            if (speech.isNotEmpty() && (selectedSpeech == null || speech.none { it.id == selectedSpeech })) {
                provider.defaultSpeechModel(speech)?.let { fallback ->
                    if (selectedSpeech != null) notices += "$selectedSpeech is no longer available. Switched to ${fallback.label}."
                    selectedSpeech = fallback.id
                    settings.setSelectedSpeechModel(provider.id, fallback.id)
                }
            }

            _state.update {
                it.copy(
                    models = text,
                    speechModels = speech,
                    selectedId = selected,
                    selectedSpeechId = selectedSpeech,
                    loading = false,
                    notice = notices.joinToString(" ").ifEmpty { null },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            _state.update { it.copy(loading = false, error = e.message) }
        }
    }

    /** resolveModelId returns the text model to call. If none is chosen yet it loads the list and takes the default. */
    suspend fun resolveModelId(): String {
        val provider = currentProvider()
        settings.selectedModel(provider.id)?.let { return it }
        refresh()
        return settings.selectedModel(provider.id)
            ?: throw AiException(AiFailure.ModelUnavailable, "No model is chosen. Open the model picker and choose one.")
    }

    /** resolveSpeechModelId returns the voice model to call, loading the list first if none is chosen yet. */
    suspend fun resolveSpeechModelId(): String {
        val provider = currentProvider()
        if (!provider.supportsSpeech) throw AiException(AiFailure.ModelUnavailable, "${provider.name} cannot speak.")
        settings.selectedSpeechModel(provider.id)?.let { return it }
        refresh()
        return settings.selectedSpeechModel(provider.id)
            ?: throw AiException(AiFailure.ModelUnavailable, "No voice model is available for this key.")
    }

    private suspend fun currentProvider() = providers.get(settings.selectedProvider())
}
