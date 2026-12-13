package dev.openlingo.app.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.app.ModelController
import dev.openlingo.app.ui.ModelPickerChip
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.lesson.Feedback
import dev.openlingo.shared.lesson.Outcome

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(viewModel: LessonViewModel, models: ModelController, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.ref?.title ?: "Lesson") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                // the lesson, the tutor and "Ask why" all call the AI, so the model can be switched here
                actions = { ModelPickerChip(models, Modifier.padding(end = 8.dp)) },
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
            when (state.stage) {
                Stage.Loading -> Loading()
                Stage.Failed -> Failed(
                    state.error.orEmpty(),
                    onRetry = { viewModel.load(forceRefresh = false) },
                    onOpenSettings = onOpenSettings,
                )
                Stage.Explain -> Explanation(state, onStart = viewModel::startPractice, onRegenerate = { viewModel.load(forceRefresh = true) })
                Stage.Practice -> Practice(state, viewModel)
                Stage.Done -> Summary(state, onAgain = viewModel::retryLesson, onBack = onBack)
            }
        }
    }
}

@Composable
private fun Loading() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.padding(4.dp))
        Text("Gemini is writing this lesson. The first time takes a few seconds, after that it is saved on your phone.")
    }
}

@Composable
private fun Failed(message: String, onRetry: () -> Unit, onOpenSettings: () -> Unit) {
    Text(message, color = MaterialTheme.colorScheme.error)
    Text(
        "If it keeps failing, switch the model at the top of the screen and try again.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onRetry) { Text("Try again") }
        OutlinedButton(onClick = onOpenSettings) { Text("Open settings") }
    }
}

@Composable
private fun Explanation(state: LessonUiState, onStart: () -> Unit, onRegenerate: () -> Unit) {
    val lesson = state.lesson ?: return
    Text("Level ${state.ref?.level.orEmpty()}", style = MaterialTheme.typography.labelLarge)
    Text(lesson.explanation, style = MaterialTheme.typography.bodyLarge)
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start ${lesson.exercises.size} exercises") }
    TextButton(onClick = onRegenerate) { Text("Write a new version of this lesson") }
}

@Composable
private fun Practice(state: LessonUiState, viewModel: LessonViewModel) {
    val exercise = state.exercise ?: return
    LinearProgressIndicator(
        progress = { if (state.total == 0) 0f else state.index.toFloat() / state.total },
        modifier = Modifier.fillMaxWidth(),
    )
    Text("Exercise ${state.index + 1} of ${state.total}", style = MaterialTheme.typography.labelLarge)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(exercise.prompt, style = MaterialTheme.typography.titleMedium)
            val locked = state.feedback != null || state.checking
            if (exercise.isChoice()) {
                exercise.choices.forEach { choice ->
                    ChoiceRow(choice, selected = state.input == choice, enabled = !locked) { viewModel.onInputChange(choice) }
                }
            } else {
                OutlinedTextField(
                    value = state.input,
                    onValueChange = viewModel::onInputChange,
                    label = { Text("Your answer") },
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { viewModel.check() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val feedback = state.feedback
    if (feedback == null) {
        Button(
            onClick = viewModel::check,
            enabled = state.input.isNotBlank() && !state.checking,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (state.checking) "Checking..." else "Check") }
    } else {
        FeedbackCard(feedback)
        AskWhy(state.ask, viewModel)
        val last = state.index + 1 >= state.total
        Button(onClick = viewModel::next, modifier = Modifier.fillMaxWidth()) { Text(if (last) "Finish" else "Next") }
    }
}

// a typed exercise has no choices, even when the model labelled it multiple choice
private fun Exercise.isChoice() = type == ExerciseType.MULTIPLE_CHOICE && choices.isNotEmpty()

@Composable
private fun ChoiceRow(choice: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(choice, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun FeedbackCard(feedback: Feedback) {
    val container = when (feedback.outcome) {
        Outcome.CORRECT -> MaterialTheme.colorScheme.primaryContainer
        Outcome.ALMOST -> MaterialTheme.colorScheme.tertiaryContainer
        Outcome.WRONG -> MaterialTheme.colorScheme.errorContainer
    }
    Card(colors = CardDefaults.cardColors(containerColor = container), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when (feedback.outcome) {
                    Outcome.CORRECT -> "Correct"
                    Outcome.ALMOST -> "Almost"
                    Outcome.WRONG -> "Not quite"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            if (!feedback.isCorrect) Text("Answer: ${feedback.expected}", style = MaterialTheme.typography.bodyLarge)
            if (feedback.message.isNotBlank()) Text(feedback.message)
        }
    }
}

@Composable
private fun AskWhy(ask: AskState, viewModel: LessonViewModel) {
    var open by remember { mutableStateOf(false) }
    if (!open) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Ask why") }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = ask.question,
            onValueChange = viewModel::onQuestionChange,
            label = { Text("Ask the teacher") },
            enabled = !ask.asking,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = viewModel::askWhy, enabled = ask.question.isNotBlank() && !ask.asking) {
            Text(if (ask.asking) "Asking..." else "Ask")
        }
        ask.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        ask.answer?.let { Card(modifier = Modifier.fillMaxWidth()) { Text(it, modifier = Modifier.padding(16.dp)) } }
    }
}

@Composable
private fun Summary(state: LessonUiState, onAgain: () -> Unit, onBack: () -> Unit) {
    Text("Lesson complete", style = MaterialTheme.typography.headlineSmall)
    Text("${state.correct} of ${state.total} correct", style = MaterialTheme.typography.titleMedium)
    if (state.mistakes.isNotEmpty()) {
        Text("Review", style = MaterialTheme.typography.titleMedium)
        state.mistakes.forEach { exercise ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(exercise.prompt)
                    Text("Answer: ${exercise.answer}", style = MaterialTheme.typography.bodyLarge)
                    if (exercise.explanation.isNotBlank()) Text(exercise.explanation, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Practise again") }
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to units") }
}
