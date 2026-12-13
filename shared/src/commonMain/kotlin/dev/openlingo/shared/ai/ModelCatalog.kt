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
    val models: List<AiModel> = emptyList(),
    val selectedId: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
) {
    /** selected is the chosen model. It falls back to the bare id when the list is not loaded. */
    val selected: AiModel? get() = models.firstOrNull { it.id == selectedId } ?: selectedId?.let { AiModel(it, it) }
}

/**
 * ModelCatalog holds the live model list of the selected provider and the user's choice.
 * Every screen that uses AI shows the same state, so a switch made on one screen applies everywhere.
 */
class ModelCatalog(
    private val providers: AiProviders,
    private val keys: ApiKeyStore,
    private val settings: SettingsStore,
    private val cache: ModelListCache,
) {
    private val _state = MutableStateFlow(ModelCatalogState())
    val state: StateFlow<ModelCatalogState> = _state.asStateFlow()

    /** restore loads the saved provider, choice and last known list without touching the network. */
    suspend fun restore() {
        val provider = currentProvider()
        _state.value = ModelCatalogState(
            providerId = provider.id,
            providerName = provider.name,
            models = cache.get(provider.id).orEmpty(),
            selectedId = settings.selectedModel(provider.id),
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

    /**
     * refresh asks the provider for its current models. On failure the last known list stays,
     * and the error is shown next to it.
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
            val models = provider.listModels(key)
            if (models.isEmpty()) {
                _state.update { it.copy(loading = false, error = "${provider.name} returned no usable models for this key.") }
                return
            }
            cache.put(provider.id, models)

            var selected = settings.selectedModel(provider.id)
            var notice: String? = null
            if (selected == null || models.none { it.id == selected }) {
                val fallback = provider.defaultModel(models)
                if (fallback != null) {
                    if (selected != null) notice = "$selected is no longer available. Switched to ${fallback.label}."
                    selected = fallback.id
                    settings.setSelectedModel(provider.id, fallback.id)
                }
            }
            _state.update { it.copy(models = models, selectedId = selected, loading = false, notice = notice) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            _state.update { it.copy(loading = false, error = e.message) }
        }
    }

    /** resolveModelId returns the model to call. If none is chosen yet it loads the list and takes the default. */
    suspend fun resolveModelId(): String {
        val provider = currentProvider()
        settings.selectedModel(provider.id)?.let { return it }
        refresh()
        return settings.selectedModel(provider.id)
            ?: throw AiException(AiFailure.ModelUnavailable, "No model is chosen. Open the model picker and choose one.")
    }

    private suspend fun currentProvider() = providers.get(settings.selectedProvider())
}
