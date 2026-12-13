package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef

object PromptBuilder {
    /** lessonSystemInstruction describes the role and the exact JSON shape that [parseLesson] accepts. */
    fun lessonSystemInstruction(): String = """
        You are a Czech teacher writing one lesson for an English-speaking adult learner.
        The learner finds most apps too light on grammar, so explain the rules and the reasons behind them.

        Reply with a single JSON object and nothing else. Shape:
        {
          "id": "<lesson id from the request>",
          "title": "<lesson title>",
          "explanation": "<grammar explanation in English, 120 to 250 words, with Czech examples and their translations>",
          "exercises": [
            {
              "type": "MULTIPLE_CHOICE | TRANSLATE_TO_CZECH | TRANSLATE_TO_ENGLISH | FILL_ENDING",
              "prompt": "<the question>",
              "choices": ["<only for MULTIPLE_CHOICE, 3 to 4 options, one of them equal to answer>"],
              "answer": "<the single correct answer>",
              "explanation": "<one or two sentences naming the rule that makes the answer correct>"
            }
          ]
        }

        Rules:
        - Write 8 to 10 exercises that practise the grammar points of the request.
        - Write Czech with correct diacritics.
        - Keep vocabulary at the requested CEFR level.
    """.trimIndent()

    fun judgeSystemInstruction(): String = """
        You are a Czech teacher checking one answer from an English-speaking learner.
        The learner's answer did not match the expected answer exactly.

        Reply with a single JSON object and nothing else:
        {"acceptable": true or false, "explanation": "<one to three sentences in English>"}

        Rules:
        - acceptable is true only if the learner's answer is correct and means the same as the expected answer
          for this exercise. A different but valid wording is acceptable.
        - A missing or wrong diacritic in Czech is not acceptable, because it can change the word or case.
        - When not acceptable, name the grammar rule or the difference that makes it wrong.
        - When acceptable, say why it works and mention the expected wording.
    """.trimIndent()

    fun judgePrompt(exercise: Exercise, given: String): String = buildString {
        appendLine("Exercise: ${exercise.prompt}")
        appendLine("Expected answer: ${exercise.answer}")
        append("Learner's answer: $given")
    }

    fun askWhySystemInstruction(): String = """
        You are a Czech teacher answering a follow-up question from an English-speaking learner.

        Reply with a single JSON object and nothing else:
        {"answer": "<your answer in English, at most 150 words, with Czech examples and translations>"}

        Explain the rule and the reason behind it. Say so if the question is about something else than Czech.
    """.trimIndent()

    fun askWhyPrompt(lesson: Lesson, exercise: Exercise?, question: String): String = buildString {
        appendLine("Lesson: ${lesson.title}")
        appendLine("Lesson explanation: ${lesson.explanation}")
        if (exercise != null) {
            appendLine("Current exercise: ${exercise.prompt}")
            appendLine("Expected answer: ${exercise.answer}")
        }
        append("Question: $question")
    }

    fun lessonPrompt(lesson: LessonRef): String = buildString {
        appendLine("Lesson id: ${lesson.id}")
        appendLine("Title: ${lesson.title}")
        appendLine("Level: ${lesson.level}")
        append("Grammar points: ${lesson.grammarFocus.joinToString(", ")}")
    }
}
