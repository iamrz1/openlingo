package dev.openlingo.shared.progress

import kotlin.test.Test
import kotlin.test.assertEquals

class StreakTest {
    @Test
    fun noPracticeMeansNoStreak() {
        assertEquals(0, currentStreak(emptySet(), today = 100))
    }

    @Test
    fun countsConsecutiveDaysEndingToday() {
        assertEquals(3, currentStreak(setOf(98, 99, 100), today = 100))
    }

    @Test
    fun aStreakNotYetExtendedTodayIsStillAlive() {
        assertEquals(2, currentStreak(setOf(98, 99), today = 100))
    }

    @Test
    fun aMissedDayBreaksTheStreak() {
        assertEquals(0, currentStreak(setOf(97, 98), today = 100))
        assertEquals(1, currentStreak(setOf(97, 98, 100), today = 100), "only today counts after the gap")
    }

    @Test
    fun onlyTheRunEndingNowCounts() {
        assertEquals(2, currentStreak(setOf(10, 11, 12, 13, 99, 100), today = 100))
    }

    @Test
    fun aFutureDayDoesNotCount() {
        assertEquals(0, currentStreak(setOf(101), today = 100))
    }
}
