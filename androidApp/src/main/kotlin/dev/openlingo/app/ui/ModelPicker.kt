package dev.openlingo.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ModelController
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.ai.ModelKind

/**
 * ModelPickerChip shows the current AI model and opens a sheet to switch it. The sheet has a tab for the
 * text model and one for the voice model. Put the chip on every screen that calls the AI, so the model can
 * be changed where a problem shows up.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerChip(controller: ModelController, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(ModelKind.TEXT) }

    AssistChip(
        onClick = { open = true },
        label = {
            Text(
                state.selected?.label ?: "Choose model",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
        },
        modifier = modifier,
    )

    if (open) {
        // the list is live, so it is fetched each time the sheet opens
        LaunchedEffect(Unit) { controller.refresh() }
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            val voice = kind == ModelKind.SPEECH
            val models = if (voice) state.speechModels else state.models
            val selectedId = if (voice) state.selectedSpeechId else state.selectedId

            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Model, ${state.providerName}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.loading) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                    else TextButton(onClick = controller::refresh) { Text("Refresh") }
                }
                if (state.supportsSpeech) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !voice, onClick = { kind = ModelKind.TEXT }, label = { Text("Text") })
                        FilterChip(selected = voice, onClick = { kind = ModelKind.SPEECH }, label = { Text("Voice") })
                    }
                    Text(
                        if (voice) "Reads the lesson aloud. If it fails, the phone's own voice is used."
                        else "Writes lessons, checks answers and answers questions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (models.isEmpty() && !state.loading && state.error == null) {
                    Text(if (voice) "This key has no voice models. The phone's voice is used instead." else "No models loaded yet.")
                }
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(models, key = { it.id }) { model ->
                        ModelRow(
                            model = model,
                            selected = model.id == selectedId,
                            onClick = {
                                if (voice) controller.selectSpeech(model.id) else controller.select(model.id)
                                open = false
                            },
                        )
                    }
                }
                Text(
                    "The list comes from ${state.providerName} and applies to every screen that uses AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun ModelRow(model: AiModel, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(model.label)
            if (model.label != model.id) {
                Text(model.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
