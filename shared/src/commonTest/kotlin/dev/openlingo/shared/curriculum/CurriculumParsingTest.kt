package dev.openlingo.shared.curriculum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CurriculumParsingTest {
    private val sample = """
        {
          "units": [
            {
              "id": "u1",
              "title": "Základy",
              "summary": "First steps.",
              "lessons": [
                { "id": "u1-l1", "title": "Greetings", "grammarFocus": ["formal vs informal"] },
                { "id": "u1-l2", "title": "Být", "level": "A1", "extra": "ignored" }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesUnitsAndLessons() {
        val curriculum = parseCurriculum(sample)

        assertEquals(1, curriculum.units.size)
        assertEquals(listOf("u1-l1", "u1-l2"), curriculum.units[0].lessons.map { it.id })
        assertEquals("A1", curriculum.units[0].lessons[0].level)
        assertEquals(listOf("formal vs informal"), curriculum.units[0].lessons[0].grammarFocus)
    }

    @Test
    fun findsLessonById() {
        val curriculum = parseCurriculum(sample)

        assertEquals("Být", assertNotNull(curriculum.lesson("u1-l2")).title)
        assertNull(curriculum.lesson("missing"))
    }
}
