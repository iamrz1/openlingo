package dev.openlingo.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ReviewUiState(
    /** due is how many mistakes can be reviewed now, and waiting how many are not due yet. */
    val due: Int = 0,
    val waiting: Int = 0,
)

class ReviewViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    /** refresh reads the queue again, e.g. when the tab is opened or after a review session. */
    fun refresh() {
        viewModelScope.launch {
            val counts = container.reviewQueue.counts(container.today.epochDay())
            _state.value = ReviewUiState(due = counts.due, waiting = counts.waiting)
            container.refreshDueReviews()
        }
    }
}
