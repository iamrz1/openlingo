package dev.openlingo.shared.progress

import dev.openlingo.shared.domain.Exercise
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** ReviewItem is a mistake that comes back until it is known. */
@Serializable
data class ReviewItem(
    val key: String,
    val lessonId: String,
    val exercise: Exercise,
    /** box is 1 to 5. A higher box is known better and comes back later. */
    val box: Int,
    val dueDay: Long,
)

interface ReviewStore {
    suspend fun load(): List<ReviewItem>
    suspend fun save(items: List<ReviewItem>)
}

data class ReviewCounts(val due: Int, val waiting: Int) {
    val total: Int get() = due + waiting
}

/**
 * ReviewQueue brings mistakes back at growing gaps (spaced repetition, the Leitner way). A new mistake
 * comes back after a day. Each right answer moves it to a higher box with a longer gap, and a wrong
 * answer sends it back to the first box. After the last box a right answer retires it.
 */
class ReviewQueue(private val store: ReviewStore) {
    private val lock = Mutex()

    /** addMistakes puts the exercises in the first box, due tomorrow. A known mistake starts again from the first box. */
    suspend fun addMistakes(lessonId: String, exercises: List<Exercise>, today: Long) {
        if (exercises.isEmpty()) return
        lock.withLock {
            val byKey = store.load().associateBy { it.key }.toMutableMap()
            for (exercise in exercises) {
                val key = reviewKey(lessonId, exercise)
                byKey[key] = ReviewItem(key, lessonId, exercise, box = 1, dueDay = today + GAPS_IN_DAYS.first())
            }
            store.save(byKey.values.toList())
        }
    }

    /** due returns the mistakes that are due today or earlier, the longest waiting first. */
    suspend fun due(today: Long, limit: Int = SESSION_SIZE): List<ReviewItem> =
        lock.withLock { store.load() }
            .filter { it.dueDay <= today }
            .sortedWith(compareBy({ it.dueDay }, { it.box }, { it.key }))
            .take(limit)

    suspend fun counts(today: Long): ReviewCounts {
        val items = lock.withLock { store.load() }
        val due = items.count { it.dueDay <= today }
        return ReviewCounts(due = due, waiting = items.size - due)
    }

    /** record moves each item up a box when it was right, or back to the first box when it was wrong. */
    suspend fun record(results: List<Pair<ReviewItem, Boolean>>, today: Long) {
        if (results.isEmpty()) return
        lock.withLock {
            val byKey = store.load().associateBy { it.key }.toMutableMap()
            for ((item, right) in results) {
                val current = byKey[item.key] ?: continue
                if (!right) {
                    byKey[item.key] = current.copy(box = 1, dueDay = today + GAPS_IN_DAYS.first())
                } else if (current.box >= GAPS_IN_DAYS.size) {
                    byKey.remove(item.key)
                } else {
                    val box = current.box + 1
                    byKey[item.key] = current.copy(box = box, dueDay = today + GAPS_IN_DAYS[box - 1])
                }
            }
            store.save(byKey.values.toList())
        }
    }

    companion object {
        /** GAPS_IN_DAYS is how long an item waits in box 1, 2, 3, 4 and 5. */
        val GAPS_IN_DAYS = listOf(1, 2, 4, 8, 16)
        const val SESSION_SIZE = 10
    }
}

/** reviewKey identifies an exercise by its content, so a regenerated lesson does not duplicate it. */
fun reviewKey(lessonId: String, exercise: Exercise): String =
    "$lessonId|${exercise.type}|${exercise.prompt}|${exercise.answer}"
