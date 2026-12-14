package dev.openlingo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ModelController
import dev.openlingo.app.ui.components.Keycap
import dev.openlingo.app.ui.theme.OL
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.ai.ModelCatalogState
import dev.openlingo.shared.ai.ModelKind

/**
 * ModelPickerChip shows the current AI model and opens a sheet to switch it. The sheet has a tab for the
 * text model and one for the voice model. Put the chip on every screen that calls the AI, so the model can
 * be changed where a problem shows up.
 */
@Composable
fun ModelPickerChip(controller: ModelController, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    ModelPickerChip(
        state = state,
        onOpened = controller::refresh,
        onRefresh = controller::refresh,
        onSelect = controller::select,
        onSelectSpeech = controller::selectSpeech,
        modifier = modifier,
    )
}

/** This overload takes the state and the actions, so the chip can be shown in tests without a controller. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerChip(
    state: ModelCatalogState,
    onOpened: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
    onSelectSpeech: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(ModelKind.TEXT) }
    val c = OL.colors

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.card)
            .border(2.dp, c.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { open = true }
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state.selected?.label ?: "Choose model",
            style = MaterialTheme.typography.titleSmall,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 130.dp),
        )
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.muted, modifier = Modifier.size(18.dp))
    }

    if (open) {
        // the list is live, so it is fetched each time the sheet opens
        LaunchedEffect(Unit) { onOpened() }
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            val voice = kind == ModelKind.SPEECH
            val models = if (voice) state.speechModels else state.models
            val selectedId = if (voice) state.selectedSpeechId else state.selectedId

            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Model, ${state.providerName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.loading) {
                        CircularProgressIndicator(color = c.blue, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                    } else {
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onRefresh).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = c.blue, modifier = Modifier.size(16.dp))
                            Text("Refresh", style = MaterialTheme.typography.titleSmall, color = c.blue)
                        }
                    }
                }

                if (state.supportsSpeech) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KindTab("Text", selected = !voice) { kind = ModelKind.TEXT }
                        KindTab("Voice", selected = voice) { kind = ModelKind.SPEECH }
                    }
                    Text(
                        if (voice) "Reads the lesson aloud. If it fails, the phone's own voice is used."
                        else "Writes lessons, checks answers and answers questions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                    )
                }
                state.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.coralLip) }
                state.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.ink) }
                if (models.isEmpty() && !state.loading && state.error == null) {
                    Text(
                        if (voice) "This key has no voice models. The phone's voice is used instead." else "No models loaded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                    )
                }

                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(models, key = { it.id }) { model ->
                        ModelRow(
                            model = model,
                            selected = model.id == selectedId,
                            onClick = {
                                if (voice) onSelectSpeech(model.id) else onSelect(model.id)
                                open = false
                            },
                        )
                    }
                }

                Text(
                    "The list comes from ${state.providerName} when you open this sheet, and applies to every screen that uses AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    modifier = Modifier.padding(bottom = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun KindTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = OL.colors
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected) c.blueDeep else c.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) c.blueSoft else c.card)
            .border(2.dp, if (selected) c.blue else c.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

@Composable
private fun ModelRow(model: AiModel, selected: Boolean, onClick: () -> Unit) {
    val c = OL.colors
    Keycap(
        face = if (selected) c.blueSoft else c.card,
        border = if (selected) c.blue else c.line,
        lip = if (selected) c.blue else c.line,
        modifier = Modifier.fillMaxWidth(),
        lipHeight = 3.dp,
        minHeight = 56.dp,
        selected = selected,
        role = Role.RadioButton,
        onClick = onClick,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) c.blue else c.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(c.blue))
            }
            Column {
                Text(model.label, style = MaterialTheme.typography.titleMedium, color = c.ink)
                if (model.label != model.id) {
                    Text(model.id, style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
            }
        }
    }
}
