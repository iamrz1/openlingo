package dev.openlingo.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.progress.PathUnit
import dev.openlingo.shared.progress.buildPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val path: List<PathUnit> = emptyList(),
    val hasKey: Boolean = true,
    val error: String? = null,
    val xp: Int = 0,
    val streak: Int = 0,
    /** scores maps a lesson id to the best score of that lesson, from 0 to 100. */
    val scores: Map<String, Int> = emptyMap(),
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** refresh reloads the path and re-checks the key, e.g. after returning from a lesson or from Settings. */
    fun refresh() {
        viewModelScope.launch {
            val hasKey = container.hasKey()
            _state.value = try {
                val curriculum = container.curriculum.load()
                val progress = container.tracker.snapshot()
                container.refreshDueReviews()
                HomeUiState(
                    path = buildPath(curriculum, container.progressStore.completed()),
                    hasKey = hasKey,
                    xp = progress.xp,
                    streak = progress.streak,
                    scores = progress.bestScores,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeUiState(hasKey = hasKey, error = "Could not load the curriculum.")
            }
        }
    }
}
