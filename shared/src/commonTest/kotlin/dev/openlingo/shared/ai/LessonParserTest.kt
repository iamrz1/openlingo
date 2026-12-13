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
        val e = assertFailsWith<AiException> { parseLesson("not json") }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun rejectsLessonWithoutExercises() {
        val e = assertFailsWith<AiException> {
            parseLesson("""{"id":"x","title":"x","explanation":"x","exercises":[]}""")
        }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun rejectsMultipleChoiceWhoseAnswerIsNotAChoice() {
        val broken = valid.replace("\"answer\": \"je\"", "\"answer\": \"jste\"")

        val e = assertFailsWith<AiException> { parseLesson(broken) }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun readsExamplesAndDefaultsToNoneForOlderLessons() {
        val withExamples = valid.replace(
            """"explanation": "Být means to be.",""",
            """"explanation": "Být means to be.", "examples": [{"cs": "Jsem doma.", "en": "I am at home."}, {"cs": "Je tady."}],""",
        )

        val lesson = parseLesson(withExamples)

        assertEquals(listOf("Jsem doma.", "Je tady."), lesson.examples.map { it.cs })
        assertEquals("", lesson.examples[1].en)
        assertEquals(emptyList(), parseLesson(valid).examples)
    }
}
