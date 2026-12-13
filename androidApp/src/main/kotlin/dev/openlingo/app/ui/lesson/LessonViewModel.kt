package dev.openlingo.app.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.ai.GeminiException
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.lesson.Feedback
import dev.openlingo.shared.lesson.PracticeSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Stage { Loading, Failed, Explain, Practice, Done }

/** AskState is the "Ask why" box under the feedback. */
data class AskState(
    val question: String = "",
    val asking: Boolean = false,
    val answer: String? = null,
    val error: String? = null,
)

data class LessonUiState(
    val stage: Stage = Stage.Loading,
    val ref: LessonRef? = null,
    val lesson: Lesson? = null,
    val error: String? = null,
    val exercise: Exercise? = null,
    val index: Int = 0,
    val total: Int = 0,
    val input: String = "",
    val checking: Boolean = false,
    val feedback: Feedback? = null,
    val correct: Int = 0,
    val mistakes: List<Exercise> = emptyList(),
    val ask: AskState = AskState(),
)

class LessonViewModel(private val container: AppContainer, private val lessonId: String) : ViewModel() {
    private val _state = MutableStateFlow(LessonUiState())
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    private var session: PracticeSession? = null
    private var loadJob: Job? = null

    init {
        load(forceRefresh = false)
    }

    fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        _state.value = LessonUiState(stage = Stage.Loading, ref = _state.value.ref)
        loadJob = viewModelScope.launch {
            try {
                val ref = container.curriculum.load().lesson(lessonId)
                if (ref == null) {
                    fail("This lesson does not exist.")
                    return@launch
                }
                _state.update { it.copy(ref = ref) }
                val lesson = container.lessonRepository.load(ref, forceRefresh)
                session = PracticeSession(lesson, container.tutor)
                _state.value = LessonUiState(stage = Stage.Explain, ref = ref, lesson = lesson, total = lesson.exercises.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                fail(e.message ?: "The lesson could not be created.")
            } catch (e: Exception) {
                fail("The lesson could not be loaded.")
            }
        }
    }

    fun startPractice() {
        publish(Stage.Practice)
    }

    fun onInputChange(value: String) = _state.update { it.copy(input = value) }

    fun check() {
        val s = session ?: return
        val given = _state.value.input.trim()
        if (given.isEmpty() || _state.value.checking || _state.value.feedback != null) return
        _state.update { it.copy(checking = true) }
        viewModelScope.launch {
            val feedback = s.submit(given)
            _state.update { it.copy(checking = false, feedback = feedback, correct = s.correct, mistakes = s.mistakes) }
        }
    }

    fun next() {
        val s = session ?: return
        s.next()
        publish(if (s.finished) Stage.Done else Stage.Practice)
    }

    fun retryLesson() {
        val s = session ?: return
        session = PracticeSession(s.lesson, container.tutor)
        publish(Stage.Practice)
    }

    fun onQuestionChange(value: String) = _state.update { it.copy(ask = it.ask.copy(question = value, error = null)) }

    fun askWhy() {
        val s = session ?: return
        val question = _state.value.ask.question.trim()
        if (question.isEmpty() || _state.value.ask.asking) return
        _state.update { it.copy(ask = it.ask.copy(asking = true, answer = null, error = null)) }
        viewModelScope.launch {
            val ask = try {
                val answer = container.tutor.askWhy(s.lesson, s.current, question)
                AskState(question = "", answer = answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                AskState(question = question, error = e.message)
            }
            _state.update { it.copy(ask = ask) }
        }
    }

    // rebuilds the screen state from the session for the given stage and clears per-exercise input
    private fun publish(stage: Stage) {
        val s = session ?: return
        _state.update {
            it.copy(
                stage = stage,
                exercise = s.current,
                index = s.index,
                total = s.total,
                input = "",
                checking = false,
                feedback = null,
                correct = s.correct,
                mistakes = s.mistakes,
                ask = AskState(),
            )
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(stage = Stage.Failed, error = message) }
    }
}
