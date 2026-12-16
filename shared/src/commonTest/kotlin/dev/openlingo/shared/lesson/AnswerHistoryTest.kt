package dev.openlingo.shared.lesson

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnswerHistoryTest {
    private fun entry(n: Int) = AnsweredExercise(
        Exercise(ExerciseType.TRANSLATE_TO_CZECH, "Prompt $n", answer = "Answer $n"),
        given = "Given $n",
        feedback = Feedback(Outcome.WRONG, "Because $n.", "Answer $n"),
    )

    private fun history(count: Int) = (1..count).fold(AnswerHistory()) { h, n -> h.record(entry(n)) }

    @Test
    fun withNothingAnsweredThereIsNothingToStepBackTo() {
        val h = AnswerHistory()

        assertFalse(h.canStepBack)
        assertEquals(h, h.stepBack())
        assertNull(h.viewed)
    }

    @Test
    fun steppingBackFromTheLiveExerciseShowsTheLastAnsweredOne() {
        val h = history(3).stepBack()

        assertEquals(2, h.viewing)
        assertEquals(entry(3), h.viewed)
    }

    @Test
    fun theViewShowsWhatWasAnsweredAndTold() {
        val viewed = history(2).stepBack().stepBack().viewed

        assertEquals("Given 1", viewed?.given)
        assertEquals("Because 1.", viewed?.feedback?.message)
        assertEquals("Prompt 1", viewed?.exercise?.prompt)
    }

    @Test
    fun youCanStepBackToTheFirstAnswerAndNoFurther() {
        var h = history(3)
        h = h.stepBack().stepBack().stepBack()

        assertEquals(0, h.viewing)
        assertFalse(h.canStepBack)
        assertEquals(h, h.stepBack(), "the first answer is the end of the history")
    }

    @Test
    fun steppingForwardWalksBackToTheLiveExercise() {
        var h = history(3).stepBack().stepBack().stepBack()

        h = h.stepForward()
        assertEquals(1, h.viewing)
        h = h.stepForward()
        assertEquals(2, h.viewing)
        h = h.stepForward()
        assertNull(h.viewing, "after the last answered exercise the live one is back")
        assertNull(h.viewed)
    }

    @Test
    fun steppingForwardOnTheLiveExerciseDoesNothing() {
        val h = history(2)

        assertEquals(h, h.stepForward())
    }

    @Test
    fun recordingPutsTheLiveExerciseBackOnScreen() {
        val h = history(2).stepBack().record(entry(3))

        assertNull(h.viewing)
        assertEquals(3, h.answered.size)
    }

    @Test
    fun showLiveLeavesTheHistoryAlone() {
        val h = history(2).stepBack().showLive()

        assertNull(h.viewing)
        assertEquals(2, h.answered.size)
        assertTrue(h.canStepBack)
    }
}
