package dev.openlingo.shared.lesson

import dev.openlingo.shared.domain.Exercise

/** AnsweredExercise is an exercise the learner has moved past, with what they answered and what they were told. */
data class AnsweredExercise(val exercise: Exercise, val given: String, val feedback: Feedback)

/**
 * AnswerHistory lets the learner look back at the exercises they have answered, one step at a time, without changing
 * the score. [viewing] is the position of the exercise on screen, or null for the live exercise at the front.
 */
data class AnswerHistory(val answered: List<AnsweredExercise> = emptyList(), val viewing: Int? = null) {
    /** viewed is the answered exercise on screen, or null when the live exercise is on screen. */
    val viewed: AnsweredExercise? get() = viewing?.let { answered.getOrNull(it) }

    /** canStepBack is true if there is an answered exercise before the one on screen. */
    val canStepBack: Boolean get() = (viewing ?: answered.size) > 0

    /** record adds an exercise the learner is moving on from. The live exercise is on screen again. */
    fun record(entry: AnsweredExercise) = AnswerHistory(answered + entry)

    fun stepBack(): AnswerHistory = if (canStepBack) copy(viewing = (viewing ?: answered.size) - 1) else this

    /** stepForward goes on to the next answered exercise, and from the last one to the live exercise. */
    fun stepForward(): AnswerHistory {
        val at = viewing ?: return this
        return copy(viewing = if (at + 1 >= answered.size) null else at + 1)
    }

    /** showLive puts the live exercise on screen. */
    fun showLive() = copy(viewing = null)
}
