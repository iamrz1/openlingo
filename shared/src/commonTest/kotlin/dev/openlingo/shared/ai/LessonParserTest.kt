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

    private val withWords = """
        {
          "id": "x", "title": "x", "explanation": "x",
          "words": [
            {"cs": "být", "en": "to be", "pos": "verb", "forms": ["je (is)"]},
            {"cs": "doma", "en": "at home", "pos": "adverb"},
            {"cs": "", "en": "no word"},
            {"cs": "nic", "en": ""}
          ],
          "exercises": [
            {"type": "TRANSLATE_TO_CZECH", "prompt": "She is at home.", "answer": "Ona je doma."}
          ],
          "extraWords": [
            {"cs": "ona", "en": "she", "pos": "pronoun"},
            {"cs": "být", "en": "to be", "forms": ["je (is)", "jsou (are)"]}
          ]
        }
    """.trimIndent()

    @Test
    fun readsWordCardsAndMergesTheExtraOnesIntoThem() {
        val lesson = parseLesson(withWords)

        assertEquals(listOf("být", "doma", "ona"), lesson.words.map { it.cs }, "cards without a word or a meaning are dropped")
        assertEquals(listOf("je (is)", "jsou (are)"), lesson.words.first { it.cs == "být" }.forms, "a repeated card adds its forms")
    }

    @Test
    fun aLessonWhoseCardsCoverItsExercisesIsMarkedChecked() {
        assertEquals(true, parseLesson(withWords).wordsChecked)
    }

    @Test
    fun aLessonWithMissingWordsIsNotMarkedChecked() {
        val lesson = parseLesson(withWords.replace("\"cs\": \"doma\"", "\"cs\": \"dům\""))

        assertEquals(false, lesson.wordsChecked)
    }

    @Test
    fun aLessonWithoutAnyCardsStillParses() {
        val lesson = parseLesson(valid)

        assertEquals(emptyList(), lesson.words)
        assertEquals(false, lesson.wordsChecked)
    }

    @Test
    fun aLessonCachedBeforeWordCardsDecodesWithNoCards() {
        val old = """{"id":"a","title":"A","explanation":"E","exercises":[{"type":"SPEAK","prompt":"p","answer":"a"}]}"""

        val lesson = kotlinx.serialization.json.Json.decodeFromString(dev.openlingo.shared.domain.Lesson.serializer(), old)

        assertEquals(emptyList(), lesson.words)
        assertEquals(false, lesson.wordsChecked)
    }

    @Test
    fun readsTheReplyOfTheCallThatFillsInCards() {
        val cards = parseWordCards("""```json
            {"words": [{"cs": "káva", "en": "coffee", "gender": "f.", "plural": "kávy", "forms": ["kávu (accusative)"]}, {"cs": "x", "en": ""}]}
        ```""")

        assertEquals(listOf("káva"), cards.map { it.cs })
        assertEquals("kávy", cards.single().plural)
    }

    @Test
    fun rejectsACardReplyThatIsNotJson() {
        val e = assertFailsWith<AiException> { parseWordCards("here are the cards") }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }
}
