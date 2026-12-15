package dev.openlingo.app.ui.lesson

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ModelController
import dev.openlingo.app.R
import dev.openlingo.app.ui.ModelPickerButton
import dev.openlingo.app.ui.components.AppIcon
import dev.openlingo.app.ui.components.AppProgressBar
import dev.openlingo.app.ui.components.AppTextField
import dev.openlingo.app.ui.components.ButtonKind
import dev.openlingo.app.ui.components.CardSurface
import dev.openlingo.app.ui.components.ChunkyButton
import dev.openlingo.app.ui.components.IconKeycap
import dev.openlingo.app.ui.components.Keycap
import dev.openlingo.app.ui.components.Pill
import dev.openlingo.app.ui.components.SectionLabel
import dev.openlingo.app.ui.theme.Fredoka
import dev.openlingo.app.ui.theme.OL
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.lesson.Feedback
import dev.openlingo.shared.lesson.Outcome

@Composable
fun LessonScreen(viewModel: LessonViewModel, models: ModelController, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // the system back button leaves the words and goes back to the grammar, not out of the lesson
    BackHandler(enabled = state.stage == Stage.Words) { viewModel.closeWords() }
    // in the exercises it steps back through the answers and then to the grammar, and the cross leaves the lesson
    BackHandler(enabled = state.canGoBack) { viewModel.goBack() }
    LessonContent(
        state = state,
        actions = viewModel,
        // the lesson, the tutor and "Ask why" all call the AI, so the model can be switched on every stage
        modelChip = { ModelPickerButton(models) },
        onOpenSettings = onOpenSettings,
        onBack = onBack,
    )
}

/** LessonContent draws the lesson for a given state. It has no ViewModel, so it can be shown in tests. */
@Composable
fun LessonContent(
    state: LessonUiState,
    actions: LessonActions,
    modelChip: @Composable () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OL.colors

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().imePadding()) {
        if (state.stage != Stage.Words) {
            LessonTopBar(
                onBack = {
                    actions.stopVoice()
                    onBack()
                },
                modelChip = modelChip,
                closeStyle = state.stage == Stage.Practice,
                progress = if (state.stage == Stage.Practice && state.total > 0) state.index.toFloat() / state.total else null,
            )
        }

        when (state.stage) {
            Stage.Loading -> Scrolling { Loading() }
            Stage.Failed -> Scrolling { Failed(state.error.orEmpty(), { actions.load(forceRefresh = false) }, onOpenSettings) }
            Stage.Explain -> Explanation(state, actions)
            Stage.Words -> WordsStep(state, actions, modelChip)
            Stage.Practice -> Practice(state, actions)
            Stage.Done -> Summary(state, onAgain = actions::retryLesson, onBack = onBack)
        }
    }
}

@Composable
internal fun LessonTopBar(onBack: () -> Unit, modelChip: @Composable () -> Unit, closeStyle: Boolean, progress: Float?) {
    val c = OL.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (closeStyle) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Leave the lesson",
                tint = c.muted,
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onBack),
            )
        } else {
            IconKeycap(onClick = onBack, size = 40.dp) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.ink, modifier = Modifier.size(20.dp))
            }
        }
        if (progress != null) AppProgressBar(progress, Modifier.weight(1f)) else Box(Modifier.weight(1f))
        modelChip()
    }
}

@Composable
private fun Scrolling(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}

@Composable
private fun Loading() {
    val c = OL.colors
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = c.blue, strokeWidth = 4.dp, modifier = Modifier.size(32.dp))
        Text(
            "The AI is writing this lesson. The first time takes a few seconds, after that it is saved on your phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.ink,
        )
    }
}

@Composable
private fun Failed(message: String, onRetry: () -> Unit, onOpenSettings: () -> Unit) {
    val c = OL.colors
    CardSurface(Modifier.fillMaxWidth(), container = c.coralSoft, border = c.coral) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("The lesson could not be created", style = MaterialTheme.typography.titleMedium, color = c.coralLip)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = c.coralLip)
        }
    }
    Text(
        "If it keeps failing, switch the model at the top of the screen and try again.",
        style = MaterialTheme.typography.bodyMedium,
        color = c.muted,
    )
    ChunkyButton("Try again", onClick = onRetry, modifier = Modifier.fillMaxWidth())
    ChunkyButton("Open settings", onClick = onOpenSettings, kind = ButtonKind.Secondary, modifier = Modifier.fillMaxWidth())
}

// ---------------------------------------------------------------------------------------------
// Grammar first

@Composable
private fun Explanation(state: LessonUiState, actions: LessonActions) {
    val lesson = state.lesson ?: return
    val c = OL.colors

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Pill(state.ref?.level.orEmpty())
                Text(lesson.title, style = MaterialTheme.typography.headlineLarge, color = c.ink, modifier = Modifier.padding(top = 6.dp))
            }

            CardSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Grammar")
                    Text(lesson.explanation, style = MaterialTheme.typography.bodyLarge, color = c.ink)
                }
            }

            if (lesson.examples.isNotEmpty()) {
                Text("Examples", style = MaterialTheme.typography.titleMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.Medium), color = c.muted)
                lesson.examples.forEach { example ->
                    CardSurface(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(example.cs, style = MaterialTheme.typography.titleMedium, color = c.ink)
                                if (example.en.isNotBlank()) Text(example.en, style = MaterialTheme.typography.bodySmall, color = c.muted)
                            }
                            ListenButtons(example.cs, state, actions::play)
                        }
                    }
                }
                VoiceNote(state.voiceNote)
            }
        }

        BottomBar {
            when {
                lesson.words.isNotEmpty() -> ChunkyButton(
                    "Review Vocabulary",
                    onClick = actions::openWords,
                    kind = ButtonKind.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                // the cards of an older lesson, or of one the AI left words out of, are on their way
                state.wordsLoading -> ChunkyButton(
                    "Preparing the vocabulary...",
                    onClick = {},
                    kind = ButtonKind.Secondary,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ChunkyButton(
                // coming back from an exercise picks up where the learner was
                if (state.exercise != null) "Back to the exercises" else "Start ${lesson.exercises.size} exercises",
                onClick = actions::startPractice,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Write a new version of this lesson",
                style = MaterialTheme.typography.titleSmall,
                color = c.blue,
                modifier = Modifier.clickable { actions.load(forceRefresh = true) }.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
internal fun BottomBar(
    container: Color = OL.colors.card,
    border: Color = OL.colors.line,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(container)
            // only the top edge has a line, like a sheet
            .drawBehind { drawRect(border, size = Size(size.width, 2.dp.toPx())) }
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
internal fun ListenButtons(text: String, state: LessonUiState, onPlay: (String, Boolean) -> Unit) {
    val c = OL.colors
    val normalBusy = state.voiceBusy == LessonViewModel.audioKey(text, false)
    val slowBusy = state.voiceBusy == LessonViewModel.audioKey(text, true)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconKeycap(onClick = { onPlay(text, false) }, primary = true) {
            if (normalBusy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
            } else {
                AppIcon(painterResource(R.drawable.ic_speaker), "Listen", Color.White)
            }
        }
        IconKeycap(onClick = { onPlay(text, true) }) {
            if (slowBusy) {
                CircularProgressIndicator(color = c.blue, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
            } else {
                Text("0.7×", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = c.blueDeep)
            }
        }
    }
}

@Composable
internal fun VoiceNote(note: String?) {
    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = OL.colors.muted)
}

// ---------------------------------------------------------------------------------------------
// Exercises

// live is the lesson as it is, and state is what is on screen, which is an earlier answer while the learner looks back
@Composable
private fun Practice(live: LessonUiState, actions: LessonActions) {
    val state = live.shown()
    val exercise = state.exercise ?: return
    val c = OL.colors
    val context = LocalContext.current
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) actions.listen() else actions.micDenied()
    }
    val onMic = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        // tapping while listening stops, which needs no permission
        if (granted || state.listening) actions.listen() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    val locked = state.feedback != null || state.checking

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (live.isLookingBack) {
                Text(
                    "Looking back at exercise ${state.index + 1} of ${state.total}. This does not change your score.",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.muted,
                )
            }
            Text(exercise.instruction(), style = MaterialTheme.typography.titleLarge, color = c.ink)
            exercise.shownPrompt()?.let { prompt ->
                Text(
                    prompt,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = c.ink,
                )
            }

            when {
                exercise.isChoice() -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    exercise.choices.forEachIndexed { index, choice ->
                        ChoiceRow(
                            number = index + 1,
                            text = choice,
                            selected = state.input == choice,
                            isAnswer = choice == exercise.answer,
                            checked = state.feedback != null,
                            enabled = !locked,
                            onClick = { actions.onInputChange(choice) },
                        )
                    }
                }
                else -> TypedAnswer(exercise, state, actions, locked, onMic)
            }
            VoiceNote(state.voiceNote)
        }

        val feedback = state.feedback
        if (feedback == null) {
            BottomBar {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (live.canGoBack) {
                        ChunkyButton(live.backLabel, onClick = actions::goBack, kind = ButtonKind.Secondary, modifier = Modifier.weight(2f))
                    }
                    ChunkyButton(
                        if (state.checking) "Checking..." else "Check",
                        onClick = actions::check,
                        enabled = state.input.isNotBlank() && !state.checking,
                        modifier = Modifier.weight(3f),
                    )
                }
            }
        } else {
            FeedbackPanel(feedback, exercise, state, actions, live)
        }
    }
}

private fun Exercise.instruction() = when (type) {
    ExerciseType.MULTIPLE_CHOICE -> "Choose the right answer"
    ExerciseType.TRANSLATE_TO_CZECH -> "Translate into Czech"
    ExerciseType.TRANSLATE_TO_ENGLISH -> "Translate into English"
    ExerciseType.FILL_ENDING -> "Fill in the ending"
    ExerciseType.LISTEN_AND_TYPE -> "Listen, then type what you hear"
    ExerciseType.SPEAK -> "Say it in Czech"
}

// the instruction already says what to do, so the generated "Say in Czech:" and "Listen and type" lines are not repeated
private fun Exercise.shownPrompt(): String? = when (type) {
    ExerciseType.LISTEN_AND_TYPE -> null
    ExerciseType.SPEAK -> prompt.replace(Regex("^\\s*say( it)? in czech\\s*:?\\s*", RegexOption.IGNORE_CASE), "").ifBlank { prompt }
    else -> prompt
}

// a typed exercise has no choices, even when the model labelled it multiple choice
private fun Exercise.isChoice() = type == ExerciseType.MULTIPLE_CHOICE && choices.isNotEmpty()

// only these types have a whole Czech sentence as their answer, which is worth reading aloud
private fun Exercise.answerIsCzech() =
    type == ExerciseType.TRANSLATE_TO_CZECH || type == ExerciseType.LISTEN_AND_TYPE || type == ExerciseType.SPEAK

@Composable
private fun ChoiceRow(number: Int, text: String, selected: Boolean, isAnswer: Boolean, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = OL.colors
    // after checking: the right choice is green, a wrong pick is coral, the rest stay plain
    val (face, edge, ink) = when {
        checked && isAnswer -> Triple(c.greenSoft, c.green, c.greenLip)
        checked && selected -> Triple(c.coralSoft, c.coral, c.coralLip)
        selected -> Triple(c.blueSoft, c.blue, c.blueDeep)
        else -> Triple(c.card, c.line, c.ink)
    }
    Keycap(
        face = face,
        border = edge,
        lip = edge,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 54.dp,
        enabled = enabled,
        selected = selected,
        role = Role.RadioButton,
        onClick = onClick,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).border(2.dp, edge, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(number.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp), color = ink) }
            Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp), color = ink)
        }
    }
}

@Composable
private fun TypedAnswer(exercise: Exercise, state: LessonUiState, actions: LessonActions, locked: Boolean, onMic: () -> Unit) {
    val c = OL.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (exercise.type == ExerciseType.LISTEN_AND_TYPE) ListenButtons(exercise.answer, state, actions::play)
        if (exercise.type == ExerciseType.SPEAK) MicButton(state, locked, onMic)
        AppTextField(
            value = state.input,
            onValueChange = actions::onInputChange,
            label = when (exercise.type) {
                ExerciseType.LISTEN_AND_TYPE -> "Type what you hear"
                ExerciseType.SPEAK -> "What you said (you can fix it)"
                else -> "Your answer"
            },
            enabled = !locked,
            onDone = actions::check,
            modifier = Modifier.fillMaxWidth(),
        )
        if (exercise.type == ExerciseType.SPEAK) {
            Text(
                if (state.micAvailable) "Your phone does the listening. Missing diacritics are fine when you speak."
                else "This phone has no speech recognition, so type your answer.",
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}

@Composable
private fun MicButton(state: LessonUiState, locked: Boolean, onMic: () -> Unit) {
    val c = OL.colors
    if (!state.micAvailable) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(168.dp)) {
            if (state.listening) {
                Box(Modifier.size(168.dp).clip(CircleShape).background(c.blueSoft.copy(alpha = 0.55f)))
                Box(Modifier.size(128.dp).clip(CircleShape).background(c.blueSoft))
            } else {
                Box(Modifier.size(128.dp).clip(CircleShape).background(c.blueSoft.copy(alpha = 0.6f)))
            }
            Keycap(
                face = c.blue,
                border = c.blue,
                lip = c.blueLip,
                modifier = Modifier.size(width = 96.dp, height = 102.dp),
                shape = CircleShape,
                lipHeight = 6.dp,
                minHeight = 96.dp,
                enabled = !locked,
                onClick = onMic,
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(painterResource(R.drawable.ic_mic), contentDescription = if (state.listening) "Stop listening" else "Speak", tint = Color.White, modifier = Modifier.size(42.dp))
            }
        }
        Text(
            if (state.listening) "Listening... tap to stop" else "Tap to speak",
            style = MaterialTheme.typography.titleSmall,
            color = c.blueDeep,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Feedback

@Composable
private fun FeedbackPanel(feedback: Feedback, exercise: Exercise, state: LessonUiState, actions: LessonActions, live: LessonUiState) {
    val c = OL.colors
    // a right answer is green, a close one is gold, and a wrong one is coral, but none of them is a scolding
    val look = when (feedback.outcome) {
        Outcome.CORRECT -> PanelLook(c.greenSoft, c.green, c.greenLip, ButtonKind.Success)
        Outcome.CLOSE -> PanelLook(c.goldSoft, c.gold, c.goldDeep, ButtonKind.Gold)
        Outcome.WRONG -> PanelLook(c.coralSoft, c.coral, c.coralLip, ButtonKind.Danger)
    }
    val title = when (feedback.outcome) {
        Outcome.CORRECT -> "Correct"
        Outcome.CLOSE -> "Close enough"
        Outcome.WRONG -> "Not quite"
    }
    val last = state.index + 1 >= state.total

    BottomBar(container = look.container, border = look.edge) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = look.ink)
            if (feedback.outcome != Outcome.CORRECT) {
                Text("Answer: ${feedback.expected}", style = MaterialTheme.typography.titleMedium, color = look.ink)
            }
            if (feedback.message.isNotBlank()) Text(feedback.message, style = MaterialTheme.typography.bodyMedium, color = look.ink)

            if (exercise.answerIsCzech()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Hear it", color = look.ink)
                    ListenButtons(feedback.expected, state, actions::play)
                }
            }

            AskWhy(state, feedback, actions)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (live.canGoBack) {
                    ChunkyButton(live.backLabel, onClick = actions::goBack, kind = ButtonKind.Secondary, modifier = Modifier.weight(2f))
                }
                // looking back, Next shows the next answer, and after the last one the exercise the learner left
                ChunkyButton(
                    if (last && !live.isLookingBack) "Finish" else "Next",
                    onClick = if (live.isLookingBack) actions::goForward else actions::next,
                    kind = look.kind,
                    modifier = Modifier.weight(3f),
                )
            }
        }
    }
}

private data class PanelLook(val container: Color, val edge: Color, val ink: Color, val kind: ButtonKind)

@Composable
private fun AskWhy(state: LessonUiState, feedback: Feedback, actions: LessonActions) {
    val c = OL.colors
    var open by remember(state.index, state.isLookingBack) { mutableStateOf(false) }
    val ask = state.ask

    if (!open) {
        ChunkyButton("Ask why", onClick = { open = true }, kind = ButtonKind.Secondary, height = 46.dp, modifier = Modifier.fillMaxWidth())
        return
    }

    // the tutor gets both answers, so this suggestion asks about this very mistake
    val suggestion = if (state.input.isNotBlank() && !state.input.trim().equals(feedback.expected, ignoreCase = true)) {
        "Why is it “${feedback.expected}” and not “${state.input.trim()}”?"
    } else {
        null
    }

    CardSurface(Modifier.fillMaxWidth(), container = c.card, border = c.line) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (suggestion != null && ask.question.isBlank() && ask.answer == null) {
                Text(
                    suggestion,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.blueDeep,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.blueSoft)
                        .clickable { actions.onQuestionChange(suggestion) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = ask.question,
                    onValueChange = actions::onQuestionChange,
                    label = "Ask the teacher",
                    enabled = !ask.asking,
                    onDone = actions::askWhy,
                    modifier = Modifier.weight(1f),
                )
                ChunkyButton(
                    if (ask.asking) "..." else "Ask",
                    onClick = actions::askWhy,
                    enabled = ask.question.isNotBlank() && !ask.asking,
                    height = 48.dp,
                )
            }
            ask.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.coralLip) }
            ask.answer?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.ink) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Summary

@Composable
private fun Summary(state: LessonUiState, onAgain: () -> Unit, onBack: () -> Unit) {
    val c = OL.colors
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Keycap(
                face = c.gold,
                border = c.gold,
                lip = c.goldLip,
                modifier = Modifier.size(width = 96.dp, height = 102.dp),
                shape = CircleShape,
                lipHeight = 6.dp,
                minHeight = 96.dp,
                contentPadding = PaddingValues(0.dp),
            ) { Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(52.dp)) }
            Text(
                if (state.isReview) "Review complete" else "Lesson complete",
                style = MaterialTheme.typography.headlineMedium,
                color = c.ink,
            )
            Text("${state.correct} of ${state.total} correct", style = MaterialTheme.typography.titleMedium, color = c.muted)
            state.reward?.let { reward ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RewardChip(R.drawable.ic_bolt, "+${reward.xp} XP")
                    RewardChip(R.drawable.ic_flame, if (reward.streak == 1) "1 day streak" else "${reward.streak} day streak")
                }
            }

            if (state.mistakes.isNotEmpty()) {
                Text(
                    "Worth another look",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.Medium),
                    color = c.muted,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "These come back in the Review tab tomorrow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.mistakes.forEach { exercise ->
                    CardSurface(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(exercise.prompt, style = MaterialTheme.typography.bodyMedium, color = c.muted)
                            Text(exercise.answer, style = MaterialTheme.typography.titleMedium, color = c.ink)
                            if (exercise.explanation.isNotBlank()) {
                                Text(exercise.explanation, style = MaterialTheme.typography.bodySmall, color = c.muted)
                            }
                        }
                    }
                }
            }
        }
        BottomBar {
            if (state.isReview) {
                ChunkyButton("Done", onClick = onBack, modifier = Modifier.fillMaxWidth())
            } else {
                ChunkyButton("Practise again", onClick = onAgain, modifier = Modifier.fillMaxWidth())
                ChunkyButton("Back to units", onClick = onBack, kind = ButtonKind.Secondary, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RewardChip(icon: Int, text: String) {
    val c = OL.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(2.dp, c.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = c.ink)
    }
}
