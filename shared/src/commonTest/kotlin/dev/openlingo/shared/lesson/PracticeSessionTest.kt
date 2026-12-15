package dev.openlingo.shared.lesson

import dev.openlingo.shared.FakeTutor
import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiFailure
import dev.openlingo.shared.ai.Judgement
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PracticeSessionTest {
    private val choice = Exercise(
        ExerciseType.MULTIPLE_CHOICE, "Ona ___ doma.", listOf("jsem", "je"), "je", "Third person singular.",
    )
    private val typed = Exercise(
        ExerciseType.TRANSLATE_TO_CZECH, "I am at home.", answer = "Jsem doma.", explanation = "First person: jsem.",
    )
    private val lesson = Lesson("l", "Být", "Být means to be.", listOf(choice, typed))

    @Test
    fun scoresCorrectAnswersAndFinishes() = runTest {
        val session = PracticeSession(lesson, FakeTutor())

        assertTrue(session.submit("je").isCorrect)
        session.next()
        assertTrue(session.submit("jsem doma").isCorrect)
        session.next()

        assertEquals(2, session.correct)
        assertTrue(session.finished)
        assertTrue(session.mistakes.isEmpty())
    }

    @Test
    fun wrongChoiceNeverAsksTheTutor() = runTest {
        val tutor = FakeTutor(Judgement(true, "ok"))
        val session = PracticeSession(lesson, tutor)

        val feedback = session.submit("jsem")

        assertEquals(Outcome.WRONG, feedback.outcome)
        assertEquals("Third person singular.", feedback.message)
        assertEquals(0, tutor.judged)
        assertEquals(listOf(choice), session.mistakes)
    }

    @Test
    fun missingDiacriticsAreCloseEnoughAndEncouraged() = runTest {
        val ending = Exercise(ExerciseType.FILL_ENDING, "Dám si jednu kávu", answer = "kávu")
        val tutor = FakeTutor()
        val session = PracticeSession(Lesson("l", "t", "e", listOf(ending)), tutor)

        val feedback = session.submit("kavu")

        assertEquals(Outcome.CLOSE, feedback.outcome)
        assertTrue(feedback.isCorrect)
        assertTrue(feedback.message.startsWith("Well done"))
        assertTrue(feedback.message.contains("kávu"), "it shows the perfect spelling")
        assertEquals(1, session.correct)
        assertTrue(session.mistakes.isEmpty())
        assertEquals(0, tutor.judged, "a diacritics slip does not need the tutor")
    }

    @Test
    fun theTutorCanAcceptAnotherValidWording() = runTest {
        val tutor = FakeTutor(Judgement(true, "Also correct, the pronoun can be added."))
        val session = PracticeSession(lesson, tutor)
        session.submit("je")
        session.next()

        val feedback = session.submit("Já jsem doma.")

        assertTrue(feedback.isCorrect)
        assertEquals("Jsem doma.", feedback.expected)
        assertEquals(2, session.correct)
    }

    @Test
    fun theTutorExplanationReplacesTheShippedOneWhenAnswerIsWrong() = runTest {
        val session = PracticeSession(lesson, FakeTutor(Judgement(false, "Je is third person.")))
        session.submit("je")
        session.next()

        val feedback = session.submit("Je doma.")

        assertEquals(Outcome.WRONG, feedback.outcome)
        assertEquals("Je is third person.", feedback.message)
    }

    @Test
    fun fallsBackToTheShippedExplanationWhenTheTutorFails() = runTest {
        val tutor = FakeTutor(AiException(AiFailure.Offline, "offline"))
        val session = PracticeSession(lesson, tutor)
        session.submit("je")
        session.next()

        val feedback = session.submit("Budu doma.")

        assertEquals(Outcome.WRONG, feedback.outcome)
        assertEquals("First person: jsem.", feedback.message)
        assertEquals(listOf(typed), session.mistakes)
    }

    @Test
    fun submittingTwiceKeepsTheFirstResult() = runTest {
        val session = PracticeSession(lesson, FakeTutor())

        val first = session.submit("jsem")
        val second = session.submit("je")

        assertEquals(first, second)
        assertEquals(0, session.correct)
        assertEquals(1, session.mistakes.size)
    }

    @Test
    fun submittingAfterTheEndIsAnError() = runTest {
        val session = PracticeSession(Lesson("l", "t", "e", listOf(choice)), FakeTutor())
        session.submit("je")
        session.next()

        assertFailsWith<IllegalStateException> { session.submit("je") }
    }

    private val speak = Exercise(
        ExerciseType.SPEAK, "Say in Czech: I am at home.", answer = "Jsem doma.", explanation = "First person: jsem.",
    )

    @Test
    fun aSpokenAnswerThatOnlyDiffersInDiacriticsIsCorrect() = runTest {
        val tutor = FakeTutor()
        val session = PracticeSession(Lesson("l", "t", "e", listOf(Exercise(ExerciseType.SPEAK, "Say: coffee", answer = "káva"))), tutor)

        val feedback = session.submit("kava")

        assertTrue(feedback.isCorrect)
        assertEquals(0, tutor.judged)
    }

    @Test
    fun aSpokenAnswerInDifferentWordsGoesToTheTutor() = runTest {
        val tutor = FakeTutor(Judgement(true, "The recognizer wrote 3 for tři."))
        val session = PracticeSession(Lesson("l", "t", "e", listOf(speak)), tutor)

        val feedback = session.submit("Jsem doma 3")

        assertTrue(feedback.isCorrect)
        assertEquals(1, tutor.judged)
    }

    @Test
    fun anAcceptableButImperfectAnswerFromTheTutorIsCloseEnoughToo() = runTest {
        val tutor = FakeTutor(Judgement(true, "Nice. Just add the final s.", perfect = false))
        val session = PracticeSession(Lesson("l", "t", "e", listOf(typed)), tutor)

        val feedback = session.submit("Jsem dom")

        assertEquals(Outcome.CLOSE, feedback.outcome)
        assertTrue(feedback.isCorrect)
        assertEquals(1, session.correct)
        assertTrue(session.mistakes.isEmpty())
    }

    @Test
    fun keepsTheOutcomeOfEveryExerciseInOrder() = runTest {
        val session = PracticeSession(lesson, FakeTutor())

        session.submit("je")
        session.next()
        session.submit("Budu doma.")

        assertEquals(
            listOf(ExerciseResult(choice, Outcome.CORRECT), ExerciseResult(typed, Outcome.WRONG)),
            session.results,
        )
    }

    @Test
    fun countsPerfectAnswersInARowAndStartsAgainAfterAMissOrACloseOne() = runTest {
        val ending = Exercise(ExerciseType.FILL_ENDING, "Dám si jednu kávu", answer = "kávu")
        val exercises = listOf(choice, choice, choice, ending, choice, choice)
        val session = PracticeSession(Lesson("l", "t", "e", exercises), FakeTutor())
        val runs = mutableListOf<Int>()

        for (given in listOf("je", "je", "jsem", "kavu", "je", "je")) {
            session.submit(given)
            runs += session.perfectRun
            session.next()
        }

        // right, right, wrong, close, right, right
        assertEquals(listOf(1, 2, 0, 0, 1, 2), runs)
    }

    @Test
    fun submittingTheSameExerciseAgainDoesNotGrowTheRun() = runTest {
        val session = PracticeSession(lesson, FakeTutor())

        session.submit("je")
        session.submit("je")

        assertEquals(1, session.perfectRun)
    }
}
