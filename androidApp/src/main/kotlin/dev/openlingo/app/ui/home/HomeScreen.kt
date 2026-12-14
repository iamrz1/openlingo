package dev.openlingo.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.R
import dev.openlingo.app.ui.components.ButtonKind
import dev.openlingo.app.ui.components.CardSurface
import dev.openlingo.app.ui.components.ChunkyButton
import dev.openlingo.app.ui.components.CzechFlag
import dev.openlingo.app.ui.components.IconKeycap
import dev.openlingo.app.ui.components.Keycap
import dev.openlingo.app.ui.theme.OL
import dev.openlingo.shared.progress.NodeState
import dev.openlingo.shared.progress.PathNode
import dev.openlingo.shared.progress.PathUnit

// The path zigzags: every other lesson is pushed to one side.
private val zigzag = listOf((-20).dp, 42.dp)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenLesson: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    HomeContent(state, onOpenLesson, onOpenSettings)
}

/** HomeContent draws the learning path for a given state. It has no ViewModel, so it can be shown in tests. */
@Composable
fun HomeContent(
    state: HomeUiState,
    onOpenLesson: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = OL.colors
    val listState = rememberLazyListState()

    // open on the unit the learner is working on, not on the first one
    val currentUnit = state.path.indexOfFirst { unit -> unit.nodes.any { it.state == NodeState.CURRENT } }
    val itemsBeforeUnits = (if (!state.hasKey) 1 else 0) + (if (state.error != null) 1 else 0)
    LaunchedEffect(state.path.isNotEmpty()) {
        if (currentUnit >= 0) listState.scrollToItem(currentUnit + itemsBeforeUnits)
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        TopBar(state.xp, state.streak)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!state.hasKey) item { KeyBanner(onOpenSettings) }
            state.error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
            itemsIndexed(state.path, key = { _, unit -> unit.unit.id }) { index, unit ->
                UnitSection(unit, firstUnit = index == 0, scores = state.scores, onOpenLesson = onOpenLesson)
            }
        }
    }
}

@Composable
private fun TopBar(xp: Int, streak: Int) {
    val c = OL.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(c.card)
                .border(2.dp, c.line, RoundedCornerShape(14.dp))
                .padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CzechFlag()
            Text("Čeština", style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), color = c.ink)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Stat(R.drawable.ic_flame, streak, c.goldLip, "$streak day streak")
            Stat(R.drawable.ic_bolt, xp, c.blueLip, "$xp XP")
        }
    }
}

@Composable
private fun Stat(icon: Int, value: Int, color: Color, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Image(painterResource(icon), contentDescription = description, modifier = Modifier.size(22.dp))
        Text(value.toString(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), color = color)
    }
}

@Composable
private fun KeyBanner(onOpenSettings: () -> Unit) {
    val c = OL.colors
    CardSurface(Modifier.fillMaxWidth(), container = c.goldSoft, border = c.gold) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lessons are written by an AI model, so the app needs your API key.", style = MaterialTheme.typography.bodyMedium, color = c.goldDeep)
            ChunkyButton("Add API key", onClick = onOpenSettings, height = 46.dp)
        }
    }
}

@Composable
private fun UnitSection(unit: PathUnit, firstUnit: Boolean, scores: Map<String, Int>, onOpenLesson: (String) -> Unit) {
    val c = OL.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        UnitBanner(unit)
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = if (firstUnit) 26.dp else 22.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            unit.nodes.forEachIndexed { index, node ->
                LessonNode(node, bestScore = scores[node.lesson.id], offsetX = zigzag[index % zigzag.size], onClick = { onOpenLesson(node.lesson.id) })
            }
        }
    }
}

@Composable
private fun UnitBanner(unit: PathUnit) {
    val c = OL.colors
    Keycap(
        face = c.blue,
        border = c.blue,
        lip = c.blueLip,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        lipHeight = 5.dp,
        contentAlignment = Alignment.CenterStart,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    "UNIT ${unit.unit.id.removePrefix("u")} · ${unit.nodes.firstOrNull()?.lesson?.level ?: "A1"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Text(unit.unit.title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    unit.unit.summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (unit.complete) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, contentDescription = "Complete", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun LessonNode(node: PathNode, bestScore: Int?, offsetX: Dp, onClick: () -> Unit) {
    val c = OL.colors
    Column(
        modifier = Modifier.offset(x = offsetX),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (node.state == NodeState.CURRENT) {
            StartBubble()
            Box(Modifier.size(12.dp))
        }

        val (face, border, lip, icon) = when (node.state) {
            NodeState.DONE -> NodeLook(c.gold, c.gold, c.goldLip, Color.White)
            NodeState.CURRENT -> NodeLook(c.blue, c.blue, c.blueLip, Color.White)
            NodeState.OPEN -> NodeLook(c.blueSoft, c.blue, c.blue.copy(alpha = 0.55f), c.blue)
        }
        Box(
            // the soft halo marks the lesson the path points at
            modifier = if (node.state == NodeState.CURRENT) {
                Modifier.size(88.dp).clip(CircleShape).background(c.blueSoft)
            } else {
                Modifier.size(88.dp)
            },
            contentAlignment = Alignment.Center,
        ) {
            Keycap(
                face = face,
                border = border,
                lip = lip,
                modifier = Modifier.size(width = 72.dp, height = 78.dp),
                shape = CircleShape,
                lipHeight = 6.dp,
                minHeight = 72.dp,
                onClick = onClick,
                contentPadding = PaddingValues(0.dp),
            ) {
                if (node.state == NodeState.DONE) {
                    Icon(Icons.Filled.Star, contentDescription = "Done", tint = icon, modifier = Modifier.size(34.dp))
                } else {
                    // a review closes the unit, so it gets the trophy instead of the book
                    val review = node.lesson.review
                    Icon(
                        painterResource(if (review) R.drawable.ic_trophy else R.drawable.ic_book),
                        contentDescription = if (review) "Open the review" else "Open lesson",
                        tint = icon,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }

        Text(
            node.lesson.title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        // a finished lesson shows how well it went, which is the strength of that skill
        val subtitle = if (node.state == NodeState.DONE && bestScore != null) "Best score $bestScore%" else node.lesson.grammarFocus.firstOrNull()
        subtitle?.let { focus ->
            Text(
                focus,
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

private data class NodeLook(val face: Color, val border: Color, val lip: Color, val icon: Color)

@Composable
private fun StartBubble() {
    val c = OL.colors
    Box(contentAlignment = Alignment.BottomCenter) {
        Text(
            "START",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            color = c.blue,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(c.card)
                .border(2.dp, c.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 5.dp),
        )
        // the tail of the bubble
        Box(
            Modifier
                .offset(y = 6.dp)
                .size(10.dp)
                .rotate(45f)
                .background(c.card)
                .border(2.dp, c.line),
        )
    }
}
