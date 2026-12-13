package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.ExerciseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LessonParserTest {
    private val valid = """
        {
          "id": "u1-l2",
          "title": "Být",
          "explanation": "Být means to be.",
          "exercises": [
            {
              "type": "MULTIPLE_CHOICE",
              "prompt": "Ona ___ doma.",
              "choices": ["jsem", "jsi", "je", "jsou"],
              "answer": "je",
              "explanation": "Third person singular."
            },
            { "type": "TRANSLATE_TO_CZECH", "prompt": "I am at home.", "answer": "Jsem doma." }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesValidLesson() {
        val lesson = parseLesson(valid)

        assertEquals("u1-l2", lesson.id)
        assertEquals(2, lesson.exercises.size)
        assertEquals(ExerciseType.MULTIPLE_CHOICE, lesson.exercises[0].type)
        assertEquals("", lesson.exercises[1].explanation)
    }

    @Test
    fun stripsMarkdownFence() {
        val lesson = parseLesson("```json\n$valid\n```")

        assertEquals("Být", lesson.title)
    }

    @Test
    fun rejectsInvalidJson() {
        val e = assertFailsWith<GeminiException> { parseLesson("not json") }

        assertEquals(GeminiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun rejectsLessonWithoutExercises() {
        val e = assertFailsWith<GeminiException> {
            parseLesson("""{"id":"x","title":"x","explanation":"x","exercises":[]}""")
        }

        assertEquals(GeminiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun rejectsMultipleChoiceWhoseAnswerIsNotAChoice() {
        val broken = valid.replace("\"answer\": \"je\"", "\"answer\": \"jste\"")

        val e = assertFailsWith<GeminiException> { parseLesson(broken) }

        assertEquals(GeminiFailure.MalformedResponse, e.reason)
    }
}
