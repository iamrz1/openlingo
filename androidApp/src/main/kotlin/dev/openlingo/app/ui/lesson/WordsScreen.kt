package dev.openlingo.app.ui.lesson

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.openlingo.app.ui.components.ButtonKind
import dev.openlingo.app.ui.components.ChunkyButton
import dev.openlingo.app.ui.components.Keycap
import dev.openlingo.app.ui.components.SectionLabel
import dev.openlingo.app.ui.theme.Fredoka
import dev.openlingo.app.ui.theme.OL
import dev.openlingo.shared.domain.WordCard
import kotlinx.coroutines.launch

/**
 * WordsStep lets the learner flip through the word cards of the lesson before the exercises. The front of a
 * card shows the Czech word, so the learner can try to recall the meaning, and tapping it turns the card over.
 * [startPage] and [startFlipped] only set where a test starts.
 */
@Composable
fun WordsStep(
    state: LessonUiState,
    actions: LessonActions,
    modelChip: @Composable () -> Unit,
    startPage: Int = 0,
    startFlipped: Boolean = false,
) {
    val words = state.lesson?.words.orEmpty()
    if (words.isEmpty()) return
    val pager = rememberPagerState(initialPage = startPage) { words.size }
    val scope = rememberCoroutineScope()
    val c = OL.colors
    val page = pager.currentPage
    val last = page == words.size - 1

    Column(Modifier.fillMaxSize()) {
        LessonTopBar(
            onBack = actions::closeWords,
            modelChip = modelChip,
            closeStyle = true,
            progress = (page + 1f) / words.size,
        )
        Text(
            "Word ${page + 1} of ${words.size}",
            style = MaterialTheme.typography.labelMedium,
            color = c.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            pageSpacing = 12.dp,
        ) { index ->
            val word = words[index]
            // a card that was turned over stays turned over when it is swiped away and back
            var flipped by rememberSaveable(word.cs) { mutableStateOf(startFlipped) }
            FlipCard(word, flipped, onFlip = { flipped = !flipped }, state = state, actions = actions)
        }

        BottomBar {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ChunkyButton(
                    if (page == 0) "Grammar" else "Back",
                    onClick = {
                        if (page == 0) actions.closeWords() else scope.launch { pager.animateScrollToPage(page - 1) }
                    },
                    kind = ButtonKind.Secondary,
                    modifier = Modifier.weight(1f),
                )
                ChunkyButton(
                    if (last) "Start ${state.total} exercises" else "Next",
                    onClick = {
                        if (last) actions.startPractice() else scope.launch { pager.animateScrollToPage(page + 1) }
                    },
                    modifier = Modifier.weight(if (last) 2f else 1f),
                )
            }
        }
    }
}

@Composable
private fun FlipCard(word: WordCard, flipped: Boolean, onFlip: () -> Unit, state: LessonUiState, actions: LessonActions) {
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "flip",
    )
    val c = OL.colors

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f * density
            },
    ) {
        Keycap(
            face = c.card,
            border = c.line,
            lip = c.line,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            lipHeight = 5.dp,
            onClick = onFlip,
            contentAlignment = Alignment.TopStart,
            contentPadding = PaddingValues(20.dp),
        ) {
            // past the half way point of the turn the back shows, drawn mirrored back to the right way round
            if (rotation <= 90f) {
                CardFront(word, state, actions)
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { CardBack(word, state, actions) }
            }
        }
    }
}

@Composable
private fun CardFront(word: WordCard, state: LessonUiState, actions: LessonActions) {
    val c = OL.colors
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (word.pos.isNotBlank()) SectionLabel(word.pos, color = c.muted)
        Text(
            word.cs,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp, lineHeight = 50.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 14.dp),
        )
        ListenButtons(word.cs, state, actions::play)
        Text(
            "Tap the card to see what it means",
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
            modifier = Modifier.padding(top = 28.dp),
        )
        VoiceNote(state.voiceNote)
    }
}

@Composable
private fun CardBack(word: WordCard, state: LessonUiState, actions: LessonActions) {
    val c = OL.colors
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(word.cs, style = MaterialTheme.typography.titleMedium, color = c.muted)
            Text(
                word.en,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
                color = c.ink,
            )
        }

        val tags = listOfNotNull(
            word.pos.takeIf { it.isNotBlank() },
            word.gender.takeIf { it.isNotBlank() },
            word.plural.takeIf { it.isNotBlank() }?.let { "plural: $it" },
        )
        if (tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { tags.forEach { Tag(it) } }
        }

        if (word.forms.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("Forms in this lesson")
                word.forms.forEach { form -> Text(form, style = MaterialTheme.typography.titleSmall, color = c.ink) }
            }
        }

        word.example?.let { example ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Example")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(example.cs, style = MaterialTheme.typography.titleMedium, color = c.ink)
                        if (example.en.isNotBlank()) Text(example.en, style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                    ListenButtons(example.cs, state, actions::play)
                }
            }
        }

        if (word.note.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("Good to know")
                Text(word.note, style = MaterialTheme.typography.bodyMedium, color = c.ink)
            }
        }
        VoiceNote(state.voiceNote)
    }
}

@Composable
private fun Tag(text: String) {
    val c = OL.colors
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
        color = c.blueDeep,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.blueSoft)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
