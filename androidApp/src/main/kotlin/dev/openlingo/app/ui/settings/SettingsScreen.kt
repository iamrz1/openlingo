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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ModelController
import dev.openlingo.app.ui.ModelPickerChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, models: ModelController, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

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
            if (state.providers.size > 1) {
                Text("AI service", style = MaterialTheme.typography.titleMedium)
                state.providers.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = option.id == state.providerId,
                                role = Role.RadioButton,
                                onClick = { viewModel.selectProvider(option.id) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option.id == state.providerId, onClick = null)
                        Text(option.name, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            Text("${state.providerName} API key", style = MaterialTheme.typography.titleMedium)
            Text(
                if (state.hasKey) "A key is saved on this phone." else "No key saved yet.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!state.hasKey) KeyHelpCard(state)

            OutlinedTextField(
                value = state.keyInput,
                onValueChange = viewModel::onKeyChange,
                label = { Text(if (state.hasKey) "Paste a new key to replace it" else "Paste your key here") },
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
                OutlinedButton(onClick = { clipboard.getText()?.text?.let(viewModel::onKeyChange) }) { Text("Paste") }
                Button(
                    onClick = viewModel::saveKey,
                    enabled = state.keyInput.isNotBlank() && state.status != KeyStatus.Validating,
                ) { Text("Save key") }
                if (state.hasKey) {
                    OutlinedButton(onClick = viewModel::removeKey) { Text("Remove") }
                }
            }
            Text(
                "The key stays on this phone, encrypted. It is only sent to ${state.providerName}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Model", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModelPickerChip(models)
                Text(
                    "Also available on every screen that uses AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun KeyHelpCard(state: SettingsUiState) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val url = state.keyHelp.consoleUrl

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("How to get a key", style = MaterialTheme.typography.titleSmall)
            state.keyHelp.steps.forEachIndexed { index, step -> Text("${index + 1}. $step") }
            SelectionContainer { Text(url, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { openLink(uriHandler::openUri, url) }) { Text("Open page") }
                OutlinedButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(url)) }) { Text("Copy link") }
            }
        }
    }
}

// openUri throws when no app can handle the link, which should not crash the settings screen
private fun openLink(open: (String) -> Unit, url: String) {
    try {
        open(url)
    } catch (e: Exception) {
        // the link stays visible and copyable, so the user can open it by hand
    }
}
