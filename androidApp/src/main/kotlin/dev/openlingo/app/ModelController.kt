package dev.openlingo.app

import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.ModelCatalogState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ModelController lets any screen show and change the AI model without owning the work.
 * It runs on the app scope, so a refresh that was started on one screen is not cancelled by leaving it.
 */
class ModelController(private val catalog: ModelCatalog, private val scope: CoroutineScope) {
    val state: StateFlow<ModelCatalogState> = catalog.state

    fun refresh() {
        scope.launch { catalog.refresh() }
    }

    fun select(modelId: String) {
        scope.launch { catalog.select(modelId) }
    }

    fun selectSpeech(modelId: String) {
        scope.launch { catalog.selectSpeech(modelId) }
    }

    fun selectProvider(id: String) {
        scope.launch {
            catalog.selectProvider(id)
            catalog.refresh()
        }
    }
}
