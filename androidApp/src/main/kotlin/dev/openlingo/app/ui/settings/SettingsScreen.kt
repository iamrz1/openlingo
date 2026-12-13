package dev.openlingo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.shared.ai.GeminiModels

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Gemini API key", style = MaterialTheme.typography.titleMedium)
            Text(
                if (state.hasKey) "A key is saved on this device." else "No key saved yet.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = state.keyInput,
                onValueChange = viewModel::onKeyChange,
                label = { Text("Paste a key from aistudio.google.com/app/apikey") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            when (val status = state.status) {
                KeyStatus.Validating -> Text("Checking the key...")
                KeyStatus.Saved -> Text("Key saved.", color = MaterialTheme.colorScheme.primary)
                is KeyStatus.Error -> Text(status.message, color = MaterialTheme.colorScheme.error)
                KeyStatus.Idle -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = viewModel::saveKey,
                    enabled = state.keyInput.isNotBlank() && state.status != KeyStatus.Validating,
                ) { Text("Save key") }
                if (state.hasKey) {
                    OutlinedButton(onClick = viewModel::removeKey) { Text("Remove key") }
                }
            }

            Text("Model", style = MaterialTheme.typography.titleMedium)
            GeminiModels.all.forEach { model ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = state.selectedModel == model.id,
                            role = Role.RadioButton,
                            onClick = { viewModel.selectModel(model.id) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.selectedModel == model.id, onClick = null)
                    Text(model.label, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
