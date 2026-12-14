package dev.openlingo.app.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.openlingo.app.ui.components.CardSurface
import dev.openlingo.app.ui.components.ChunkyButton
import dev.openlingo.app.ui.components.SectionLabel
import dev.openlingo.app.ui.theme.OL
import dev.openlingo.shared.progress.ReviewQueue

@Composable
fun ReviewScreen(viewModel: ReviewViewModel, onPractise: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    ReviewContent(state, onPractise)
}

/** ReviewContent draws the Review tab for a given state. It has no ViewModel, so it can be shown in tests. */
@Composable
fun ReviewContent(state: ReviewUiState, onPractise: () -> Unit) {
    val c = OL.colors
    val session = minOf(state.due, ReviewQueue.SESSION_SIZE)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Review", style = MaterialTheme.typography.headlineLarge, color = c.ink)

        CardSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(if (state.due > 0) "Ready now" else "All caught up")
                Text(
                    if (state.due > 0) "${state.due} to review" else "Nothing to review",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink,
                )
                Text(
                    when {
                        state.due > 0 && state.due > session -> "A session has $session of them. The rest wait for the next one."
                        state.due > 0 -> "Answer them again to make them stick."
                        state.waiting > 0 -> "${state.waiting} more ${if (state.waiting == 1) "is" else "are"} waiting for their day."
                        else -> "Wrong answers in lessons come back here the next day."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                )
                ChunkyButton(
                    if (state.due > 0) "Practise $session" else "Practise",
                    onClick = onPractise,
                    enabled = state.due > 0,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (state.due > 0 && state.waiting > 0) {
            Text(
                "${state.waiting} more ${if (state.waiting == 1) "is" else "are"} waiting for their day.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
            )
        }

        CardSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("How it works")
                Text(
                    "A mistake comes back after 1, 2, 4, 8 and 16 days. Each right answer moves it to a longer gap, " +
                        "and a wrong one sends it back to 1 day. After the last right answer it is done.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink,
                )
                Text("Every right answer is worth 10 XP.", style = MaterialTheme.typography.bodyMedium, color = c.muted)
            }
        }
    }
}
