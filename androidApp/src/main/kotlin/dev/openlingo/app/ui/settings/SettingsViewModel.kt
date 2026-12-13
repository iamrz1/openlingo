package dev.openlingo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.ai.GeminiException
import dev.openlingo.shared.ai.GeminiModels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface KeyStatus {
    data object Idle : KeyStatus
    data object Validating : KeyStatus
    data object Saved : KeyStatus
    data class Error(val message: String) : KeyStatus
}

data class SettingsUiState(
    val hasKey: Boolean = false,
    val keyInput: String = "",
    val status: KeyStatus = KeyStatus.Idle,
    val selectedModel: String = GeminiModels.DEFAULT_ID,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val hasKey = container.apiKeyStore.get() != null
            val model = container.settingsStore.selectedModel()
            _state.update { it.copy(hasKey = hasKey, selectedModel = model) }
        }
    }

    fun onKeyChange(value: String) = _state.update { it.copy(keyInput = value, status = KeyStatus.Idle) }

    fun saveKey() {
        val key = _state.value.keyInput.trim()
        if (key.isEmpty()) return
        _state.update { it.copy(status = KeyStatus.Validating) }
        viewModelScope.launch {
            try {
                container.geminiClient.validateApiKey(key)
                container.apiKeyStore.set(key)
                _state.update { it.copy(hasKey = true, keyInput = "", status = KeyStatus.Saved) }
            } catch (e: GeminiException) {
                _state.update { it.copy(status = KeyStatus.Error(e.message ?: "The key could not be checked.")) }
            }
        }
    }

    fun removeKey() {
        viewModelScope.launch {
            container.apiKeyStore.clear()
            _state.update { it.copy(hasKey = false, status = KeyStatus.Idle) }
        }
    }

    fun selectModel(id: String) {
        _state.update { it.copy(selectedModel = id) }
        viewModelScope.launch { container.settingsStore.setSelectedModel(id) }
    }
}
