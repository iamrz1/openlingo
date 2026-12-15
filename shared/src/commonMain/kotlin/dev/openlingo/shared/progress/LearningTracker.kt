package dev.openlingo.shared.progress

import dev.openlingo.shared.lesson.ExerciseResult
import dev.openlingo.shared.lesson.Outcome

/** SessionReward is what a finished lesson or review earned. [streakExtended] is true for the first practice of a day. */
data class SessionReward(val xp: Int, val streak: Int, val streakExtended: Boolean = false)

/** ProgressSnapshot is what the home screen shows. */
data class ProgressSnapshot(
    val xp: Int,
    val streak: Int,
    val reviews: ReviewCounts,
    val bestScores: Map<String, Int>,
)

/** LearningTracker records what happens when a lesson or a review session ends. */
class LearningTracker(
    private val progress: ProgressStore,
    private val stats: StatsStore,
    private val review: ReviewQueue,
    private val today: Today,
) {
    /** finishLesson marks the lesson done, pays XP, keeps the best score, and queues the wrong answers for review. */
    suspend fun finishLesson(lessonId: String, results: List<ExerciseResult>): SessionReward {
        val day = today.epochDay()
        val right = results.count { it.outcome != Outcome.WRONG }
        val percent = if (results.isEmpty()) 0 else right * 100 / results.size

        progress.markCompleted(lessonId)
        // a close answer counts as right, so only real mistakes come back
        review.addMistakes(lessonId, results.filter { it.outcome == Outcome.WRONG }.map { it.exercise }, day)

        val before = stats.load()
        val after = before.copy(
            xp = before.xp + right * XP_PER_RIGHT_ANSWER,
            activeDays = before.activeDays + day,
            bestScores = before.bestScores + (lessonId to maxOf(percent, before.bestScores[lessonId] ?: 0)),
        )
        stats.save(after)
        return SessionReward(right * XP_PER_RIGHT_ANSWER, currentStreak(after.activeDays, day), streakExtended = day !in before.activeDays)
    }

    /** finishReview moves the reviewed items between boxes and pays XP. [items] and [results] are in the same order. */
    suspend fun finishReview(items: List<ReviewItem>, results: List<ExerciseResult>): SessionReward {
        val day = today.epochDay()
        val outcomes = items.zip(results).map { (item, result) -> item to (result.outcome != Outcome.WRONG) }
        review.record(outcomes, day)

        val right = outcomes.count { it.second }
        val before = stats.load()
        val after = before.copy(xp = before.xp + right * XP_PER_RIGHT_ANSWER, activeDays = before.activeDays + day)
        stats.save(after)
        return SessionReward(right * XP_PER_RIGHT_ANSWER, currentStreak(after.activeDays, day), streakExtended = day !in before.activeDays)
    }

    suspend fun snapshot(): ProgressSnapshot {
        val day = today.epochDay()
        val current = stats.load()
        return ProgressSnapshot(
            xp = current.xp,
            streak = currentStreak(current.activeDays, day),
            reviews = review.counts(day),
            bestScores = current.bestScores,
        )
    }

    companion object {
        const val XP_PER_RIGHT_ANSWER = 10
    }
}
