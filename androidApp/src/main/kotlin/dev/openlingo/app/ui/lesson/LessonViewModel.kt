package dev.openlingo.app.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.openlingo.app.AppContainer
import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.lesson.AnswerHistory
import dev.openlingo.shared.lesson.AnsweredExercise
import dev.openlingo.shared.lesson.Feedback
import dev.openlingo.shared.lesson.PracticeSession
import dev.openlingo.shared.progress.ReviewItem
import dev.openlingo.shared.progress.SessionReward
import dev.openlingo.shared.progress.completesUnit
import dev.openlingo.shared.sound.SoundCues
import dev.openlingo.shared.sound.SoundDesign
import dev.openlingo.shared.sound.SoundEffect
import dev.openlingo.shared.voice.SpeechException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Stage { Loading, Failed, Explain, Words, Practice, Done }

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
    /** voiceBusy is the key of the audio being fetched or played, see [LessonViewModel.audioKey]. */
    val voiceBusy: String? = null,
    val listening: Boolean = false,
    val micAvailable: Boolean = true,
    val voiceNote: String? = null,
    /** isReview is true for the session that brings old mistakes back, which has no grammar page. */
    val isReview: Boolean = false,
    /** reward is what the finished session earned. It is null until the result has been saved. */
    val reward: SessionReward? = null,
    /** wordsLoading is true while the word cards of the lesson are being completed in the background. */
    val wordsLoading: Boolean = false,
    /** history is the exercises the learner has moved past, which can be looked at again but not changed. */
    val history: AnswerHistory = AnswerHistory(),
) {
    /** isLookingBack is true while an exercise that was already answered is on screen. */
    val isLookingBack: Boolean get() = history.viewed != null

    /**
     * canGoBack is true when Back has somewhere to go: an earlier answer, or the grammar page from the first exercise.
     * A review has no grammar page. It waits while an answer is being checked, so the check cannot be lost.
     */
    val canGoBack: Boolean get() = stage == Stage.Practice && !checking && (history.canStepBack || !isReview)

    /** backLabel names where Back goes. */
    val backLabel: String get() = if (history.canStepBack) "Back" else "Grammar"

    /** shown is the state the exercise screen draws: the exercise on screen with the answer and feedback that go with it. */
    fun shown(): LessonUiState {
        val viewed = history.viewed ?: return this
        return copy(
            exercise = viewed.exercise,
            index = history.viewing ?: index,
            input = viewed.given,
            feedback = viewed.feedback,
            checking = false,
        )
    }
}

/** LessonActions is what the lesson screens can ask for. The ViewModel does the work, and tests can pass a fake. */
interface LessonActions {
    fun load(forceRefresh: Boolean)
    fun startPractice()
    fun openWords()
    fun closeWords()
    fun onInputChange(value: String)
    fun check()
    fun next()

    /** goBack shows the previous exercise, and from the first one the grammar page. */
    fun goBack()

    /** goForward is Next while looking back: it shows the next answered exercise, and then the live one. */
    fun goForward()
    fun retryLesson()
    fun onQuestionChange(value: String)
    fun askWhy()
    fun play(text: String, slow: Boolean = false)
    fun listen()
    fun micDenied()
    fun stopVoice()
}

class LessonViewModel(private val container: AppContainer, private val lessonId: String) : ViewModel(), LessonActions {
    private val _state = MutableStateFlow(LessonUiState())
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    private var session: PracticeSession? = null

    // the items of a review session, in the same order as its exercises
    private var reviewItems: List<ReviewItem> = emptyList()
    private var loadJob: Job? = null
    private var wordsJob: Job? = null
    private var voiceJob: Job? = null

    // counts voice actions, so a cancelled one that finishes late cannot reset the state of the next one
    private var voiceToken = 0

    init {
        _state.update { it.copy(micAvailable = container.speechRecognizer.isAvailable()) }
        load(forceRefresh = false)
    }

    override fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        wordsJob?.cancel()
        stopVoice()
        _state.value = LessonUiState(
            stage = Stage.Loading,
            ref = _state.value.ref,
            micAvailable = _state.value.micAvailable,
            isReview = lessonId == REVIEW_LESSON_ID,
        )
        loadJob = viewModelScope.launch {
            try {
                if (lessonId == REVIEW_LESSON_ID) {
                    loadReview()
                    return@launch
                }
                val ref = container.curriculum.load().lesson(lessonId)
                if (ref == null) {
                    fail("This lesson does not exist.")
                    return@launch
                }
                _state.update { it.copy(ref = ref) }
                val lesson = container.lessonRepository.load(ref, forceRefresh)
                session = PracticeSession(lesson, container.tutor)
                _state.value = LessonUiState(
                    stage = Stage.Explain,
                    ref = ref,
                    lesson = lesson,
                    total = lesson.exercises.size,
                    micAvailable = _state.value.micAvailable,
                )
                completeWords(lesson)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                fail(e.message ?: "The lesson could not be created.")
            } catch (e: Exception) {
                fail("The lesson could not be loaded.")
            }
        }
    }

    // a review is the mistakes that are due, practised like a lesson but without a grammar page
    private suspend fun loadReview() {
        val items = container.reviewQueue.due(container.today.epochDay())
        if (items.isEmpty()) {
            fail("Nothing is due for review right now. Mistakes come back a day after you make them.")
            return
        }
        reviewItems = items
        val lesson = Lesson(REVIEW_LESSON_ID, "Review", "", items.map { it.exercise })
        session = PracticeSession(lesson, container.tutor)
        _state.update { it.copy(ref = LessonRef(REVIEW_LESSON_ID, "Review"), lesson = lesson, total = items.size) }
        publish(Stage.Practice)
    }

    // most lessons come with all their cards, and the others get the missing ones while the learner reads the grammar
    private fun completeWords(lesson: Lesson) {
        if (lesson.wordsChecked) return
        _state.update { it.copy(wordsLoading = true) }
        wordsJob = viewModelScope.launch {
            val completed = try {
                container.lessonRepository.completeWords(lesson)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                // the lesson stays unchecked, so the next time it is opened the call is tried again
                lesson
            }
            _state.update { if (it.lesson?.id == lesson.id) it.copy(lesson = completed, wordsLoading = false) else it }
        }
    }

    override fun openWords() {
        stopVoice()
        _state.update { it.copy(stage = Stage.Words) }
    }

    override fun closeWords() {
        stopVoice()
        _state.update { it.copy(stage = Stage.Explain) }
    }

    // coming back from the grammar page picks up where the learner was, with their typed answer and feedback
    override fun startPractice() {
        if (_state.value.exercise != null) {
            stopVoice()
            _state.update { it.copy(stage = Stage.Practice) }
        } else {
            publish(Stage.Practice)
        }
    }

    // the answer box belongs to the live exercise, so a typed letter never lands on one that is being looked at
    override fun onInputChange(value: String) = _state.update { if (it.isLookingBack) it else it.copy(input = value) }

    override fun check() {
        val s = session ?: return
        val given = _state.value.input.trim()
        if (given.isEmpty() || _state.value.checking || _state.value.feedback != null || _state.value.isLookingBack) return
        _state.update { it.copy(checking = true) }
        viewModelScope.launch {
            val feedback = s.submit(given)
            // a sound must not play over the voice, so anything being said or heard stops first
            stopVoice()
            container.sounds.play(SoundCues.forAnswer(feedback.outcome, s.perfectRun))
            _state.update { it.copy(checking = false, feedback = feedback, correct = s.correct, mistakes = s.mistakes) }
        }
    }

    override fun next() {
        val s = session ?: return
        val now = _state.value
        val feedback = now.feedback ?: return
        val exercise = now.exercise ?: return
        val history = now.history.record(AnsweredExercise(exercise, now.input.trim(), feedback))
        s.next()
        if (s.finished) finish(s)
        _state.update { it.copy(history = history) }
        publish(if (s.finished) Stage.Done else Stage.Practice)
    }

    override fun goBack() {
        val now = _state.value
        if (!now.canGoBack) return
        stopVoice()
        if (now.history.canStepBack) {
            _state.update { it.copy(history = it.history.stepBack(), ask = AskState(), voiceNote = null) }
        } else {
            // the live exercise comes back with the learner's answer when they start again from the grammar page
            _state.update { it.copy(stage = Stage.Explain, history = it.history.showLive(), ask = AskState(), voiceNote = null) }
        }
    }

    override fun goForward() {
        stopVoice()
        _state.update { it.copy(history = it.history.stepForward(), ask = AskState(), voiceNote = null) }
    }

    // finishing the exercises completes a lesson, pays XP, and queues the wrong answers for review
    private fun finish(s: PracticeSession) {
        viewModelScope.launch {
            val isReview = lessonId == REVIEW_LESSON_ID
            // this has to be read before the lesson is saved as done
            val unitFinished = !isReview &&
                completesUnit(container.curriculum.load(), container.progressStore.completed(), lessonId)
            val reward = if (isReview) {
                container.tracker.finishReview(reviewItems, s.results)
            } else {
                container.tracker.finishLesson(lessonId, s.results)
            }
            val fanfare = SoundCues.forSummary(s.correct, s.total, unitFinished)
            container.sounds.play(fanfare)
            container.refreshDueReviews()
            _state.update { it.copy(reward = reward) }

            // the streak sound comes after the fanfare, and only if the learner is still looking at the summary
            if (reward.streakExtended) {
                delay(SoundDesign.lengthMs(fanfare) + STREAK_PAUSE_MS)
                if (_state.value.stage == Stage.Done) container.sounds.play(SoundEffect.STREAK)
            }
        }
    }

    override fun retryLesson() {
        val s = session ?: return
        session = PracticeSession(s.lesson, container.tutor)
        _state.update { it.copy(history = AnswerHistory()) }
        publish(Stage.Practice)
    }

    override fun onQuestionChange(value: String) = _state.update { it.copy(ask = it.ask.copy(question = value, error = null)) }

    override fun askWhy() {
        val s = session ?: return
        val question = _state.value.ask.question.trim()
        if (question.isEmpty() || _state.value.ask.asking) return
        _state.update { it.copy(ask = it.ask.copy(asking = true, answer = null, error = null)) }
        viewModelScope.launch {
            val ask = try {
                // while looking back the question is about the exercise on screen, not the live one
                val viewed = _state.value.history.viewed
                val answer = container.tutor.askWhy(s.lesson, viewed?.exercise ?: s.current, viewed?.given ?: _state.value.input, question)
                AskState(question = "", answer = answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                AskState(question = question, error = e.message)
            }
            _state.update { it.copy(ask = ask) }
        }
    }

    /** play reads the text aloud. Playing the same audio again stops it. */
    override fun play(text: String, slow: Boolean) {
        val key = audioKey(text, slow)
        if (_state.value.voiceBusy == key) {
            stopVoice()
            return
        }
        stopVoice()
        val token = ++voiceToken
        _state.update { it.copy(voiceBusy = key, voiceNote = null) }
        voiceJob = viewModelScope.launch {
            try {
                val result = container.speechSynthesizer.speak(text, slow)
                _state.update { it.copy(voiceNote = result.note) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechException) {
                _state.update { it.copy(voiceNote = e.message) }
            } finally {
                _state.update { if (voiceToken == token) it.copy(voiceBusy = null) else it }
            }
        }
    }

    /** listen records the learner and puts the transcript in the answer box, where it can be fixed before checking. */
    override fun listen() {
        if (_state.value.listening) {
            stopVoice()
            return
        }
        stopVoice()
        val token = ++voiceToken
        _state.update { it.copy(listening = true, voiceNote = null) }
        voiceJob = viewModelScope.launch {
            try {
                val heard = container.speechRecognizer.listen()
                if (heard == null) {
                    _state.update { it.copy(voiceNote = "I did not catch that. Tap the microphone and try again.") }
                } else {
                    _state.update { it.copy(input = heard) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechException) {
                _state.update { it.copy(voiceNote = e.message) }
            } finally {
                _state.update { if (voiceToken == token) it.copy(listening = false) else it }
            }
        }
    }

    override fun micDenied() = _state.update { it.copy(voiceNote = "Allow the microphone to speak your answers, or type them.") }

    override fun stopVoice() {
        voiceJob?.cancel()
        voiceJob = null
        _state.update { it.copy(voiceBusy = null, listening = false) }
    }

    // rebuilds the screen state from the session for the given stage and clears per-exercise input
    private fun publish(stage: Stage) {
        stopVoice()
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
                voiceNote = null,
                reward = null,
            )
        }
    }

    companion object {
        /** REVIEW_LESSON_ID is the id of the review session, in place of a lesson id. */
        const val REVIEW_LESSON_ID = "review"

        // a short pause between the fanfare and the streak sound, so they do not run into each other
        private const val STREAK_PAUSE_MS = 150L

        /** audioKey identifies one audio request, so a button can show that its own audio is loading. */
        fun audioKey(text: String, slow: Boolean) = "${if (slow) "slow" else "normal"}|$text"
    }

    private fun fail(message: String) {
        _state.update { it.copy(stage = Stage.Failed, error = message) }
    }
}
