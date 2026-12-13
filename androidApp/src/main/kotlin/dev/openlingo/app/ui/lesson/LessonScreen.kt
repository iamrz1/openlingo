package dev.openlingo.app.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType

// Placeholder until phase 1 generates exercises with Gemini.
private val sampleExercise = Exercise(
    type = ExerciseType.MULTIPLE_CHOICE,
    prompt = "Ona ___ doma. (She is at home.)",
    choices = listOf("jsem", "jsi", "je", "jsou"),
    answer = "je",
    explanation = "Ona is third person singular, so the form of být is je.",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(viewModel: LessonViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.lesson?.title ?: "Lesson") },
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
            val lesson = state.lesson
            when {
                state.loading -> Text("Loading...")
                lesson == null -> Text("This lesson does not exist.", color = MaterialTheme.colorScheme.error)
                else -> {
                    Text("Level ${lesson.level}", style = MaterialTheme.typography.labelLarge)
                    lesson.grammarFocus.forEach { Text("• $it") }
                    Text(
                        "The grammar explanation will be written by Gemini in the next phase.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    ExerciseCard(sampleExercise)
                }
            }
        }
    }
}

@Composable
private fun ExerciseCard(exercise: Exercise) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var checked by rememberSaveable { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(exercise.prompt, style = MaterialTheme.typography.titleMedium)
            exercise.choices.forEach { choice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected == choice,
                            enabled = !checked,
                            role = Role.RadioButton,
                            onClick = { selected = choice },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected == choice, onClick = null, enabled = !checked)
                    Text(choice, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (checked) {
                val correct = selected == exercise.answer
                Text(
                    if (correct) "Correct." else "Not quite. The answer is ${exercise.answer}.",
                    color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Text(exercise.explanation)
            } else {
                Button(onClick = { checked = true }, enabled = selected != null) { Text("Check") }
            }
        }
    }
}
