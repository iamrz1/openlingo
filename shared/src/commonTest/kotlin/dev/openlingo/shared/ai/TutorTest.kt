package dev.openlingo.shared.ai

import dev.openlingo.shared.FakeProvider
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.session
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TutorTest {
    private val exercise = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "I am at home.", answer = "Jsem doma.")
    private val lesson = Lesson("l", "Být", "Být means to be.", listOf(exercise))

    @Test
    fun judgeReadsTheVerdictAndSendsTheAnswerToCheck() = runTest {
        val gemini = FakeProvider("""{"acceptable": true, "explanation": "Also fine."}""")

        val judgement = AiTutor(session(gemini)).judge(exercise, "Já jsem doma.")

        assertEquals(Judgement(true, "Also fine."), judgement)
        val prompt = gemini.calls.single().prompt
        assertTrue(prompt.contains("Jsem doma."))
        assertTrue(prompt.contains("Já jsem doma."))
    }

    @Test
    fun judgeAcceptsAFencedReply() = runTest {
        val gemini = FakeProvider("```json\n{\"acceptable\": false, \"explanation\": \"Wrong form.\"}\n```")

        val judgement = AiTutor(session(gemini)).judge(exercise, "Je doma.")

        assertEquals(Judgement(false, "Wrong form."), judgement)
    }

    @Test
    fun judgeRejectsAReplyThatIsNotJson() = runTest {
        val e = assertFailsWith<AiException> {
            AiTutor(session(FakeProvider("Sure, it is fine."))).judge(exercise, "x")
        }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }

    @Test
    fun askWhyReturnsTheAnswerAndSendsTheLessonContext() = runTest {
        val gemini = FakeProvider("""{"answer": "Because být is irregular."}""")

        val answer = AiTutor(session(gemini)).askWhy(lesson, exercise, "Why jsem?")

        assertEquals("Because být is irregular.", answer)
        val prompt = gemini.calls.single().prompt
        assertTrue(prompt.contains("Být means to be."))
        assertTrue(prompt.contains("Why jsem?"))
    }

    @Test
    fun askWhyRejectsAnEmptyAnswer() = runTest {
        val e = assertFailsWith<AiException> {
            AiTutor(session(FakeProvider("""{"answer": "  "}"""))).askWhy(lesson, null, "Why?")
        }

        assertEquals(AiFailure.MalformedResponse, e.reason)
    }
}
