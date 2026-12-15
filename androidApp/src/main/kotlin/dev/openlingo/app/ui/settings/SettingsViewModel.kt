package dev.openlingo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.KeyHelp
import kotlinx.coroutines.CancellationException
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

data class ProviderOption(val id: String, val name: String)

data class SettingsUiState(
    val providers: List<ProviderOption> = emptyList(),
    val providerId: String = "",
    val providerName: String = "",
    val keyHelp: KeyHelp = KeyHelp("", emptyList()),
    val hasKey: Boolean = false,
    val keyInput: String = "",
    val status: KeyStatus = KeyStatus.Idle,
    val soundEffects: Boolean = true,
    val aiVoice: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
        // the saved switch may be read after this screen opens, so the screen follows it
        viewModelScope.launch {
            container.sounds.enabled.collect { on -> _state.update { it.copy(soundEffects = on) } }
        }
    }

    fun onAiVoice(on: Boolean) {
        _state.update { it.copy(aiVoice = on) }
        viewModelScope.launch { container.settingsStore.setAiVoiceEnabled(on) }
    }

    fun onSoundEffects(on: Boolean) {
        viewModelScope.launch { container.sounds.setEnabled(on) }
    }

    fun onKeyChange(value: String) = _state.update { it.copy(keyInput = value.trim(), status = KeyStatus.Idle) }

    fun selectProvider(id: String) {
        if (id == _state.value.providerId) return
        viewModelScope.launch {
            container.settingsStore.setSelectedProvider(id)
            load()
        }
        container.models.selectProvider(id)
    }

    fun saveKey() {
        val key = _state.value.keyInput
        if (key.isEmpty()) return
        val provider = container.providers.get(_state.value.providerId)
        _state.update { it.copy(status = KeyStatus.Validating) }
        viewModelScope.launch {
            try {
                provider.validateKey(key)
                container.apiKeyStore.set(provider.id, key)
                _state.update { it.copy(hasKey = true, keyInput = "", status = KeyStatus.Saved) }
                // a new key can unlock a different set of models, so load the list right away
                container.models.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                _state.update { it.copy(status = KeyStatus.Error(e.message ?: "The key could not be checked.")) }
            }
        }
    }

    fun removeKey() {
        viewModelScope.launch {
            container.apiKeyStore.clear(_state.value.providerId)
            _state.update { it.copy(hasKey = false, status = KeyStatus.Idle) }
        }
    }

    private suspend fun load() {
        val provider = container.providers.get(container.settingsStore.selectedProvider())
        _state.value = SettingsUiState(
            providers = container.providers.all.map { ProviderOption(it.id, it.name) },
            providerId = provider.id,
            providerName = provider.name,
            keyHelp = provider.keyHelp,
            hasKey = container.apiKeyStore.get(provider.id) != null,
            soundEffects = container.sounds.enabled.value,
            aiVoice = container.settingsStore.aiVoiceEnabled(),
        )
    }
}
