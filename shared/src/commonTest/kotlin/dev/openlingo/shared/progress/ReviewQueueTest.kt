package dev.openlingo.shared.progress

import dev.openlingo.shared.FakeReviewStore
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReviewQueueTest {
    private val a = Exercise(ExerciseType.FILL_ENDING, "Dám si jednu kávu", answer = "kávu")
    private val b = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "I am at home.", answer = "Jsem doma.")
    private val today = 1_000L

    private fun queue(store: FakeReviewStore = FakeReviewStore()) = ReviewQueue(store) to store

    @Test
    fun aNewMistakeComesBackTomorrow() = runTest {
        val (queue, _) = queue()

        queue.addMistakes("l1", listOf(a), today)

        assertTrue(queue.due(today).isEmpty(), "not due on the day it was made")
        assertEquals(listOf(a), queue.due(today + 1).map { it.exercise })
        assertEquals(ReviewCounts(due = 0, waiting = 1), queue.counts(today))
        assertEquals(ReviewCounts(due = 1, waiting = 0), queue.counts(today + 1))
    }

    @Test
    fun theSameMistakeIsNotQueuedTwice() = runTest {
        val (queue, store) = queue()

        queue.addMistakes("l1", listOf(a), today)
        queue.addMistakes("l1", listOf(a), today + 5)

        assertEquals(1, store.items.size)
        assertEquals(today + 6, store.items.single().dueDay, "a repeated mistake starts again")
    }

    @Test
    fun theSameExerciseInAnotherLessonIsAnotherItem() = runTest {
        val (queue, store) = queue()

        queue.addMistakes("l1", listOf(a), today)
        queue.addMistakes("l2", listOf(a), today)

        assertEquals(2, store.items.size)
    }

    @Test
    fun aRightAnswerMovesUpABoxWithALongerGap() = runTest {
        val (queue, store) = queue()
        queue.addMistakes("l1", listOf(a), today)

        var day = today + 1
        val gaps = mutableListOf<Long>()
        for (expectedBox in 2..5) {
            queue.record(queue.due(day).map { it to true }, day)
            val item = store.items.single()
            assertEquals(expectedBox, item.box)
            gaps += item.dueDay - day
            day = item.dueDay
        }

        assertEquals(listOf(2L, 4L, 8L, 16L), gaps)
    }

    @Test
    fun aRightAnswerInTheLastBoxRetiresTheItem() = runTest {
        val (queue, store) = queue()
        queue.addMistakes("l1", listOf(a), today)
        var day = today + 1
        repeat(5) {
            queue.record(queue.due(day).map { it to true }, day)
            day = store.items.firstOrNull()?.dueDay ?: day
        }

        assertTrue(store.items.isEmpty())
        assertEquals(ReviewCounts(0, 0), queue.counts(day))
    }

    @Test
    fun aWrongAnswerSendsTheItemBackToTheFirstBox() = runTest {
        val (queue, store) = queue()
        queue.addMistakes("l1", listOf(a), today)
        queue.record(queue.due(today + 1).map { it to true }, today + 1)
        val upInBox = store.items.single()
        assertEquals(2, upInBox.box)

        queue.record(listOf(upInBox to false), upInBox.dueDay)

        assertEquals(1, store.items.single().box)
        assertEquals(upInBox.dueDay + 1, store.items.single().dueDay)
    }

    @Test
    fun dueItemsComeLongestWaitingFirstAndAreLimited() = runTest {
        val (queue, store) = queue()
        queue.addMistakes("l1", listOf(a), today)
        queue.addMistakes("l2", listOf(b), today - 3)

        val due = queue.due(today + 10)

        assertEquals(listOf("l2", "l1"), due.map { it.lessonId })
        assertEquals(1, queue.due(today + 10, limit = 1).size)
        assertEquals(2, store.items.size)
    }

    @Test
    fun recordingAnItemThatIsGoneChangesNothing() = runTest {
        val (queue, store) = queue()
        queue.addMistakes("l1", listOf(a), today)
        val item = store.items.single()
        queue.record(listOf(item to true), today + 1)
        store.items = emptyList()

        queue.record(listOf(item to true), today + 2)

        assertTrue(store.items.isEmpty())
    }
}
