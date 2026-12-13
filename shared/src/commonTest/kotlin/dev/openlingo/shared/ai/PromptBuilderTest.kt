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
}
