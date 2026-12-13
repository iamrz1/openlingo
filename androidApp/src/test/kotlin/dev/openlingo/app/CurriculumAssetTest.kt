package dev.openlingo.app

import dev.openlingo.shared.curriculum.parseCurriculum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CurriculumAssetTest {
    // unit tests run with the module directory as the working directory
    private val curriculum = parseCurriculum(File("src/main/assets/curriculum.json").readText())

    @Test
    fun shippedCurriculumParses() {
        assertEquals(3, curriculum.units.size)
        assertTrue(curriculum.units.all { it.lessons.isNotEmpty() })
    }

    @Test
    fun lessonIdsAreUnique() {
        val ids = curriculum.units.flatMap { unit -> unit.lessons.map { it.id } }

        assertEquals(ids.size, ids.toSet().size)
    }
}
