package dev.openlingo.shared.progress

import dev.openlingo.shared.FakeProgressStore
import dev.openlingo.shared.FakeReviewStore
import dev.openlingo.shared.FakeStatsStore
import dev.openlingo.shared.FixedToday
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.lesson.ExerciseResult
import dev.openlingo.shared.lesson.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LearningTrackerTest {
    private val today = FixedToday(20_000)
    private val progress = FakeProgressStore()
    private val stats = FakeStatsStore()
    private val reviewStore = FakeReviewStore()
    private val queue = ReviewQueue(reviewStore)
    private val tracker = LearningTracker(progress, stats, queue, today)

    private fun exercise(n: Int) = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "Prompt $n", answer = "Answer $n")

    private fun results(vararg outcomes: Outcome) = outcomes.mapIndexed { i, o -> ExerciseResult(exercise(i), o) }

    @Test
    fun finishingALessonMarksItDonePaysXpAndStartsAStreak() = runTest {
        val reward = tracker.finishLesson("l1", results(Outcome.CORRECT, Outcome.CORRECT, Outcome.WRONG))

        assertEquals(SessionReward(xp = 20, streak = 1, streakExtended = true), reward)
        assertEquals(setOf("l1"), progress.done)
        assertEquals(20, stats.stats.xp)
        assertEquals(setOf(20_000L), stats.stats.activeDays)
    }

    @Test
    fun aCloseAnswerEarnsXpAndIsNotQueuedForReview() = runTest {
        val reward = tracker.finishLesson("l1", results(Outcome.CLOSE, Outcome.CORRECT))

        assertEquals(20, reward.xp)
        assertTrue(reviewStore.items.isEmpty())
    }

    @Test
    fun onlyWrongAnswersAreQueuedForReview() = runTest {
        tracker.finishLesson("l1", results(Outcome.CORRECT, Outcome.WRONG, Outcome.CLOSE, Outcome.WRONG))

        assertEquals(listOf("Prompt 1", "Prompt 3"), reviewStore.items.map { it.exercise.prompt }.sorted())
    }

    @Test
    fun theBestScoreOnlyGoesUp() = runTest {
        tracker.finishLesson("l1", results(Outcome.CORRECT, Outcome.WRONG))
        assertEquals(50, stats.stats.bestScores["l1"])

        tracker.finishLesson("l1", results(Outcome.CORRECT, Outcome.CORRECT, Outcome.CORRECT, Outcome.WRONG))
        assertEquals(75, stats.stats.bestScores["l1"])

        tracker.finishLesson("l1", results(Outcome.WRONG, Outcome.WRONG))
        assertEquals(75, stats.stats.bestScores["l1"], "a worse try keeps the best score")
    }

    @Test
    fun practisingOnConsecutiveDaysBuildsTheStreak() = runTest {
        tracker.finishLesson("l1", results(Outcome.CORRECT))
        today.day += 1
        tracker.finishLesson("l2", results(Outcome.CORRECT))
        today.day += 1
        val reward = tracker.finishLesson("l3", results(Outcome.CORRECT))

        assertEquals(3, reward.streak)
        assertEquals(30, stats.stats.xp)
    }

    @Test
    fun twoLessonsOnTheSameDayCountOnce() = runTest {
        tracker.finishLesson("l1", results(Outcome.CORRECT))
        val reward = tracker.finishLesson("l2", results(Outcome.CORRECT))

        assertEquals(1, reward.streak)
    }

    @Test
    fun finishingAReviewMovesItemsAndPaysXp() = runTest {
        queue.addMistakes("l1", listOf(exercise(0), exercise(1)), today.day)
        today.day += 1
        val items = queue.due(today.day)

        val reward = tracker.finishReview(items, results(Outcome.CORRECT, Outcome.WRONG))

        assertEquals(10, reward.xp)
        assertEquals(setOf(1, 2), reviewStore.items.map { it.box }.toSet())
        assertEquals(1, reward.streak)
        assertTrue(progress.done.isEmpty(), "a review does not complete a lesson")
    }

    @Test
    fun theSnapshotShowsXpStreakAndWhatIsDue() = runTest {
        tracker.finishLesson("l1", results(Outcome.CORRECT, Outcome.WRONG))
        today.day += 1

        val snapshot = tracker.snapshot()

        assertEquals(10, snapshot.xp)
        assertEquals(1, snapshot.streak, "yesterday's streak is alive today")
        assertEquals(ReviewCounts(due = 1, waiting = 0), snapshot.reviews)
        assertEquals(mapOf("l1" to 50), snapshot.bestScores)
    }

    @Test
    fun theFirstPracticeOfADayExtendsTheStreakAndTheSecondDoesNot() = runTest {
        assertTrue(tracker.finishLesson("l1", results(Outcome.CORRECT)).streakExtended)
        assertFalse(tracker.finishLesson("l2", results(Outcome.CORRECT)).streakExtended)

        today.day += 1
        val next = tracker.finishLesson("l3", results(Outcome.CORRECT))

        assertTrue(next.streakExtended)
        assertEquals(2, next.streak)
    }

    @Test
    fun aReviewCountsAsPracticeForTheStreakSound() = runTest {
        queue.addMistakes("l1", listOf(exercise(0)), today.day)
        today.day += 1

        val reward = tracker.finishReview(queue.due(today.day), results(Outcome.CORRECT))

        assertTrue(reward.streakExtended)
    }

    @Test
    fun aDayWithOnlyWrongAnswersStillExtendsTheStreak() = runTest {
        assertTrue(tracker.finishLesson("l1", results(Outcome.WRONG)).streakExtended)
    }
}
