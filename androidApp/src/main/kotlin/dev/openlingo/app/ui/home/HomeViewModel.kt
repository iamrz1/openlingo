package dev.openlingo.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.domain.Curriculum
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val curriculum: Curriculum? = null,
    val hasKey: Boolean = true,
    val error: String? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** refresh reloads the curriculum and re-checks the key, e.g. after returning from Settings. */
    fun refresh() {
        viewModelScope.launch {
            val hasKey = container.apiKeyStore.get() != null
            _state.value = try {
                HomeUiState(container.curriculum.load(), hasKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeUiState(hasKey = hasKey, error = "Could not load the curriculum.")
            }
        }
    }
}
