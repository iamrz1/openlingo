package dev.openlingo.shared.progress

/** Today tells which day it is, as the number of days since 1970-01-01 in the learner's time zone. */
fun interface Today {
    fun epochDay(): Long
}

/**
 * currentStreak counts the days in a row on which the learner practised. A streak that was not extended
 * today is still alive until the day is over, so practising yesterday and not yet today still counts.
 */
fun currentStreak(activeDays: Set<Long>, today: Long): Int {
    var day = when {
        today in activeDays -> today
        today - 1 in activeDays -> today - 1
        else -> return 0
    }
    var streak = 0
    while (day in activeDays) {
        streak++
        day--
    }
    return streak
}
