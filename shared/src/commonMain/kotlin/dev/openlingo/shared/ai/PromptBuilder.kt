package dev.openlingo.shared.ai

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

    fun lessonPrompt(lesson: LessonRef): String = buildString {
        appendLine("Lesson id: ${lesson.id}")
        appendLine("Title: ${lesson.title}")
        appendLine("Level: ${lesson.level}")
        append("Grammar points: ${lesson.grammarFocus.joinToString(", ")}")
    }
}
