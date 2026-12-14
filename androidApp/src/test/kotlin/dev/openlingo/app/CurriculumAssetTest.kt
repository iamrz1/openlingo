package dev.openlingo.app

import dev.openlingo.shared.curriculum.parseCurriculum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CurriculumAssetTest {
    // unit tests run with the module directory as the working directory
    private val curriculum = parseCurriculum(File("src/main/assets/curriculum.json").readText())
    private val lessons = curriculum.units.flatMap { it.lessons }

    @Test
    fun hasTenUnitsAtEachLevel() {
        assertEquals(10, curriculum.units.count { it.lessons.first().level == "A1" })
        assertEquals(10, curriculum.units.count { it.lessons.first().level == "A2" })
    }

    @Test
    fun lessonAndUnitIdsAreUnique() {
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        assertEquals(curriculum.units.size, curriculum.units.map { it.id }.toSet().size)
    }

    @Test
    fun everyLessonIdStartsWithItsUnitId() {
        curriculum.units.forEach { unit ->
            unit.lessons.forEach { assertTrue("${it.id} is in ${unit.id}", it.id.startsWith(unit.id + "-")) }
        }
    }

    @Test
    fun everyUnitEndsWithOneReviewAfterAtLeastThreeLessons() {
        curriculum.units.forEach { unit ->
            val teaching = unit.lessons.dropLast(1)
            assertTrue("${unit.id} ends with a review", unit.lessons.last().review)
            assertTrue("${unit.id} has only one review", teaching.none { it.review })
            assertTrue("${unit.id} has at least 3 lessons", teaching.size >= 3)
        }
    }

    @Test
    fun everyLessonNamesItsGrammarPoints() {
        lessons.forEach { assertTrue("${it.id} has grammar points", it.grammarFocus.isNotEmpty()) }
    }

    @Test
    fun aReviewMixesAtLeastAsManyPointsAsTheUnitHasLessons() {
        curriculum.units.forEach { unit ->
            assertTrue("${unit.id} review", unit.lessons.last().grammarFocus.size >= unit.lessons.size - 1)
        }
    }

    @Test
    fun aUnitHasOneLevelAndLevelsNeverGoBack() {
        val order = listOf("A1", "A2")
        val unitLevels = curriculum.units.map { unit ->
            assertEquals("${unit.id} mixes levels", 1, unit.lessons.map { it.level }.toSet().size)
            order.indexOf(unit.lessons.first().level).also { assertTrue("${unit.id} has an unknown level", it >= 0) }
        }
        assertEquals(unitLevels.sorted(), unitLevels)
    }

    // these ids belonged to lessons that moved, and a cached lesson under an old id would show the wrong content
    @Test
    fun retiredLessonIdsAreNotReused() {
        val ids = lessons.map { it.id }.toSet()
        assertFalse(ids.contains("u3-ordering"))
        assertFalse(ids.contains("u3-numbers"))
    }
}
