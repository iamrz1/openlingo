package dev.openlingo.shared.progress

import kotlinx.serialization.Serializable

/** LearningStats is what the learner has earned so far. */
@Serializable
data class LearningStats(
    val xp: Int = 0,
    /** activeDays are the days (see [Today]) on which something was practised. */
    val activeDays: Set<Long> = emptySet(),
    /** bestScores maps a lesson id to its best score, from 0 to 100. */
    val bestScores: Map<String, Int> = emptyMap(),
)

interface StatsStore {
    suspend fun load(): LearningStats
    suspend fun save(stats: LearningStats)
}
