package dev.openlingo.shared.lesson

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import kotlinx.coroutines.CancellationException

enum class Outcome { CORRECT, ALMOST, WRONG }

data class Feedback(val outcome: Outcome, val message: String, val expected: String) {
    val isCorrect: Boolean get() = outcome == Outcome.CORRECT
}

/**
 * PracticeSession walks through the exercises of one lesson and records the score.
 * Submitting twice for the same exercise returns the first feedback, so a double tap cannot change the score.
 */
class PracticeSession(val lesson: Lesson, private val tutor: Tutor) {
    var index: Int = 0
        private set
    var correct: Int = 0
        private set

    private val missed = mutableListOf<Exercise>()
    private var feedback: Feedback? = null

    val mistakes: List<Exercise> get() = missed.toList()
    val total: Int get() = lesson.exercises.size
    val current: Exercise? get() = lesson.exercises.getOrNull(index)
    val finished: Boolean get() = index >= total

    suspend fun submit(given: String): Feedback {
        feedback?.let { return it }
        val exercise = current ?: error("the lesson is finished")

        val result = when (AnswerChecker.check(exercise.answer, given)) {
            Verdict.CORRECT -> Feedback(Outcome.CORRECT, "Correct. ${exercise.explanation}".trim(), exercise.answer)
            Verdict.DIACRITICS -> diacriticsFeedback(exercise)
            Verdict.WRONG -> judgeMismatch(exercise, given)
        }

        if (result.isCorrect) correct++ else missed += exercise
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
            Feedback(Outcome.CORRECT, "Correct. ${exercise.explanation}".trim(), exercise.answer)
        } else {
            Feedback(
                Outcome.ALMOST,
                "Almost. Watch the diacritics: ${exercise.answer}. ${exercise.explanation}".trim(),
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
                Feedback(Outcome.CORRECT, judgement.explanation, exercise.answer)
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
