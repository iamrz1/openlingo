package dev.openlingo.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ModelController
import dev.openlingo.app.ui.ModelPickerButton
import dev.openlingo.app.ui.components.AppTextField
import dev.openlingo.app.ui.components.ButtonKind
import dev.openlingo.app.ui.components.CardSurface
import dev.openlingo.app.ui.components.ChunkyButton
import dev.openlingo.app.ui.components.IconKeycap
import dev.openlingo.app.ui.components.Keycap
import dev.openlingo.app.ui.components.SectionLabel
import dev.openlingo.app.ui.theme.OL

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, models: ModelController, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        modelChip = { ModelPickerButton(models) },
        onKeyChange = viewModel::onKeyChange,
        onSaveKey = viewModel::saveKey,
        onRemoveKey = viewModel::removeKey,
        onSelectProvider = viewModel::selectProvider,
        onBack = onBack,
    )
}

/** SettingsContent draws the settings for a given state. It has no ViewModel, so it can be shown in tests. */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    modelChip: @Composable () -> Unit,
    onKeyChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    onRemoveKey: () -> Unit,
    onSelectProvider: (String) -> Unit,
    onBack: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val c = OL.colors

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconKeycap(onClick = onBack, size = 40.dp) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.ink, modifier = Modifier.size(20.dp))
            }
            Text("Settings", style = MaterialTheme.typography.titleLarge, color = c.ink)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.providers.size > 1) {
                Text("AI service", style = MaterialTheme.typography.titleMedium, color = c.ink)
                state.providers.forEach { option ->
                    val selected = option.id == state.providerId
                    Keycap(
                        face = if (selected) c.blueSoft else c.card,
                        border = if (selected) c.blue else c.line,
                        lip = if (selected) c.blue else c.line,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 52.dp,
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelectProvider(option.id) },
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(option.name, style = MaterialTheme.typography.titleMedium, color = if (selected) c.blueDeep else c.ink) }
                }
            }

            Column {
                Text("${state.providerName} API key", style = MaterialTheme.typography.headlineSmall, color = c.ink)
                Text(
                    if (state.hasKey) "A key is saved on this phone." else "No key saved yet.",
                    style = MaterialTheme.typography.titleSmall,
                    color = c.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (!state.hasKey) KeyHelpCard(state)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = state.keyInput,
                    onValueChange = onKeyChange,
                    label = if (state.hasKey) "Paste a new key to replace it" else "Paste your key here",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    onDone = onSaveKey,
                    modifier = Modifier.fillMaxWidth(),
                )
                when (val status = state.status) {
                    KeyStatus.Validating -> Text("Checking the key...", style = MaterialTheme.typography.bodyMedium, color = c.muted)
                    KeyStatus.Saved -> Text("Key saved.", style = MaterialTheme.typography.titleSmall, color = c.greenLip)
                    is KeyStatus.Error -> Text(status.message, style = MaterialTheme.typography.bodyMedium, color = c.coralLip)
                    KeyStatus.Idle -> Unit
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChunkyButton(
                        "Paste",
                        onClick = { clipboard.getText()?.text?.let(onKeyChange) },
                        kind = ButtonKind.Secondary,
                        height = 46.dp,
                    )
                    ChunkyButton(
                        "Save key",
                        onClick = onSaveKey,
                        enabled = state.keyInput.isNotBlank() && state.status != KeyStatus.Validating,
                        height = 46.dp,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.hasKey) {
                        ChunkyButton("Remove", onClick = onRemoveKey, kind = ButtonKind.Secondary, height = 46.dp)
                    }
                }
                Text(
                    "The key stays on this phone, encrypted. It is only sent to ${state.providerName}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Model and voice", style = MaterialTheme.typography.titleMedium, color = c.muted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    modelChip()
                    Text("Tap the icon to pick the text model, the voice model and the voice. The same icon is on every screen that uses AI.", style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeyHelpCard(state: SettingsUiState) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val url = state.keyHelp.consoleUrl
    val c = OL.colors

    CardSurface(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("How to get a key")
            state.keyHelp.steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${index + 1}", style = MaterialTheme.typography.titleSmall, color = c.blue)
                    Text(step, style = MaterialTheme.typography.bodyMedium, color = c.ink)
                }
            }
            SelectionContainer {
                Text(
                    url,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.blueDeep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.bg)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChunkyButton("Open page", onClick = { openLink(uriHandler::openUri, url) }, height = 46.dp, modifier = Modifier.weight(1f))
                ChunkyButton(
                    "Copy link",
                    onClick = { clipboard.setText(AnnotatedString(url)) },
                    kind = ButtonKind.Secondary,
                    height = 46.dp,
                    modifier = Modifier.weight(1f),
                )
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
