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
}
