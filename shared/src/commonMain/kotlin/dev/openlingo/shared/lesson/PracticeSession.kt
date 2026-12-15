package dev.openlingo.shared.lesson

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import kotlinx.coroutines.CancellationException

enum class Outcome {
    CORRECT,

    /** The answer is right in substance but not perfect, e.g. a missing diacritic. It counts as correct. */
    CLOSE,
    WRONG,
}

data class Feedback(val outcome: Outcome, val message: String, val expected: String) {
    /** isCorrect is true for a close answer too: it is encouraged, not marked as a mistake. */
    val isCorrect: Boolean get() = outcome != Outcome.WRONG
}

/** ExerciseResult is how one exercise went, in the order the exercises were answered. */
data class ExerciseResult(val exercise: Exercise, val outcome: Outcome)

/**
 * PracticeSession walks through the exercises of one lesson and records the score.
 * Submitting twice for the same exercise returns the first feedback, so a double tap cannot change the score.
 */
class PracticeSession(val lesson: Lesson, private val tutor: Tutor) {
    var index: Int = 0
        private set
    var correct: Int = 0
        private set

    /** perfectRun is how many answers in a row were perfect, up to the latest. A close or wrong answer starts it again. */
    var perfectRun: Int = 0
        private set

    private val missed = mutableListOf<Exercise>()
    private val answered = mutableListOf<ExerciseResult>()
    private var feedback: Feedback? = null

    val mistakes: List<Exercise> get() = missed.toList()
    val results: List<ExerciseResult> get() = answered.toList()
    val total: Int get() = lesson.exercises.size
    val current: Exercise? get() = lesson.exercises.getOrNull(index)
    val finished: Boolean get() = index >= total

    suspend fun submit(given: String): Feedback {
        feedback?.let { return it }
        val exercise = current ?: error("the lesson is finished")

        val result = when (AnswerChecker.check(exercise.answer, given)) {
            Verdict.CORRECT -> Feedback(Outcome.CORRECT, exercise.explanation, exercise.answer)
            Verdict.DIACRITICS -> diacriticsFeedback(exercise)
            Verdict.WRONG -> judgeMismatch(exercise, given)
        }

        if (result.isCorrect) correct++ else missed += exercise
        perfectRun = if (result.outcome == Outcome.CORRECT) perfectRun + 1 else 0
        answered += ExerciseResult(exercise, result.outcome)
        feedback = result
        return result
    }

    fun next() {
        feedback = null
        index++
    }

    // a recognizer cannot hear diacritics, so a spoken answer that matches without them is right
    private fun diacriticsFeedback(exercise: Exercise): Feedback =
        if (exercise.type == ExerciseType.SPEAK) {
            Feedback(Outcome.CORRECT, exercise.explanation, exercise.answer)
        } else {
            Feedback(
                Outcome.CLOSE,
                "Well done. For a perfect answer write ${exercise.answer}, because diacritics can change a Czech word. ${exercise.explanation}".trim(),
                exercise.answer,
            )
        }

    // multiple choice has exactly one right option, so only typed answers can be valid in another wording
    private suspend fun judgeMismatch(exercise: Exercise, given: String): Feedback {
        val wrong = Feedback(Outcome.WRONG, exercise.explanation, exercise.answer)
        if (exercise.type == ExerciseType.MULTIPLE_CHOICE) return wrong
        return try {
            val judgement = tutor.judge(exercise, given)
            if (judgement.acceptable) {
                Feedback(if (judgement.perfect) Outcome.CORRECT else Outcome.CLOSE, judgement.explanation, exercise.answer)
            } else {
                wrong.copy(message = judgement.explanation.ifBlank { exercise.explanation })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            // practice must work offline, so fall back to the explanation that shipped with the lesson
            wrong
        }
    }
}
