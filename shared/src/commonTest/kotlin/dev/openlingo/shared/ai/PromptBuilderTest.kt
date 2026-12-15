package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptBuilderTest {
    @Test
    fun lessonInstructionAsksForExamplesAndVoiceExercises() {
        val text = PromptBuilder.lessonSystemInstruction()

        assertTrue(text.contains("\"examples\""))
        assertTrue(text.contains("LISTEN_AND_TYPE"))
        assertTrue(text.contains("SPEAK"))
    }

    @Test
    fun judgeTellsTheModelWhenTheAnswerCameFromSpeech() {
        val spoken = Exercise(ExerciseType.SPEAK, "Say in Czech: three", answer = "tři")
        val typed = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "three", answer = "tři")

        assertTrue(PromptBuilder.judgePrompt(spoken, "3").contains("transcribed from speech"))
        assertFalse(PromptBuilder.judgePrompt(typed, "3").contains("transcribed from speech"))
    }

    @Test
    fun judgeAsksForAKindVerdictThatAcceptsSmallSlips() {
        val text = PromptBuilder.judgeSystemInstruction()

        assertTrue(text.contains("\"perfect\""))
        assertTrue(text.contains("missing diacritic"))
        assertTrue(text.contains("encouraging"))
    }

    @Test
    fun askWhyPromptHasBothAnswers() {
        val exercise = Exercise(ExerciseType.FILL_ENDING, "Dám si jednu kávu", answer = "kávu")
        val lesson = dev.openlingo.shared.domain.Lesson("l", "Jídlo", "Explanation.", listOf(exercise))

        val prompt = PromptBuilder.askWhyPrompt(lesson, exercise, "káva", "Why?")

        assertTrue(prompt.contains("Correct answer: kávu"))
        assertTrue(prompt.contains("Learner's answer: káva"))
        assertTrue(PromptBuilder.askWhySystemInstruction().contains("specific difference"))
    }

    @Test
    fun lessonPromptListsVocabularyAndGrammarPoints() {
        val prompt = PromptBuilder.lessonPrompt(
            dev.openlingo.shared.domain.LessonRef("l", "Food", "A1", listOf("accusative"), vocabulary = listOf("food and drink", "prices")),
        )

        assertTrue(prompt.contains("Vocabulary: food and drink, prices"))
        assertTrue(prompt.contains("Grammar points: accusative"))
        assertFalse(prompt.contains("review lesson"))
    }

    @Test
    fun aReviewLessonIsToldToTeachNothingNew() {
        val prompt = PromptBuilder.lessonPrompt(
            dev.openlingo.shared.domain.LessonRef("l", "Review: Food", "A1", listOf("accusative", "numbers"), review = true),
        )

        assertTrue(prompt.contains("review lesson"))
        assertTrue(prompt.contains("Teach no new grammar"))
        assertTrue(prompt.contains("Grammar points: accusative, numbers"))
    }

    @Test
    fun theLessonPromptPlansTheWordsBeforeTheExercises() {
        val text = PromptBuilder.lessonSystemInstruction()

        assertTrue(text.indexOf("\"words\": [") in 0 until text.indexOf("\"exercises\": ["), "words are written first")
        assertTrue(text.contains("\"extraWords\""))
        assertTrue(text.contains("Tiny words need no card"))
        assertTrue(text.contains("gender"), "a card has the gender of a noun")
        assertTrue(text.contains("sure of"), "the AI is told to leave out facts it is not sure of")
    }

    @Test
    fun theCardPromptListsTheMissingWordsAndTheCzechOfTheExercises() {
        val lesson = dev.openlingo.shared.domain.Lesson(
            "l", "Food", "E",
            listOf(
                Exercise(ExerciseType.TRANSLATE_TO_CZECH, "I will have a coffee.", answer = "Dám si kávu."),
                Exercise(ExerciseType.TRANSLATE_TO_ENGLISH, "Chci polévku.", answer = "I want a soup."),
            ),
        )

        val prompt = PromptBuilder.wordsPrompt(lesson, listOf("dám", "kávu", "chci", "polévku"))

        assertTrue(prompt.contains("Words without a card: dám, kávu, chci, polévku"))
        assertTrue(prompt.contains("- Dám si kávu."))
        assertTrue(prompt.contains("- Chci polévku."))
        assertFalse(prompt.contains("I will have a coffee"), "English sides are not sent as context")
        assertTrue(PromptBuilder.wordsSystemInstruction().contains("\"words\""))
    }
}
