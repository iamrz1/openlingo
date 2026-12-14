package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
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
          "examples": [
            { "cs": "<short Czech sentence that uses the grammar>", "en": "<English translation>" }
          ],
          "exercises": [
            {
              "type": "MULTIPLE_CHOICE | TRANSLATE_TO_CZECH | TRANSLATE_TO_ENGLISH | FILL_ENDING | LISTEN_AND_TYPE | SPEAK",
              "prompt": "<the question>",
              "choices": ["<only for MULTIPLE_CHOICE, 3 to 4 options, one of them equal to answer>"],
              "answer": "<the single correct answer>",
              "explanation": "<one or two sentences naming the rule that makes the answer correct>"
            }
          ]
        }

        Rules:
        - Write 3 to 5 examples. They are read aloud, so keep each to at most 8 words.
        - Write 8 to 10 exercises that practise the grammar points of the request.
        - Include one LISTEN_AND_TYPE exercise. Its prompt is "Listen and type what you hear." and its answer is
          the Czech sentence that is read aloud. The prompt must not contain the sentence.
        - Include one SPEAK exercise. Its prompt is "Say in Czech: <English sentence>" and its answer is the Czech
          sentence. Keep the sentence at most 8 words.
        - Write Czech with correct diacritics.
        - Keep vocabulary at the requested CEFR level.
    """.trimIndent()

    fun judgeSystemInstruction(): String = """
        You are a kind Czech teacher checking one answer from an English-speaking learner.
        The learner's answer did not match the expected answer exactly.

        Reply with a single JSON object and nothing else:
        {"acceptable": true or false, "perfect": true or false, "explanation": "<one to three sentences in English>"}

        Rules:
        - acceptable is true if the answer is correct in substance: it means the same as the expected answer and its
          grammar is right. A different but valid wording is acceptable.
        - A small slip is also acceptable, for example a typo or a missing diacritic, as long as it does not produce a
          different Czech word or a wrong grammatical form. Accept it but set perfect to false.
        - perfect is true only when nothing needs correcting.
        - When not acceptable, name the grammar rule or the difference that makes it wrong.
        - When acceptable but not perfect, start by encouraging the learner, then say what to fix.
        - When acceptable and perfect, say why it works and mention the expected wording.
    """.trimIndent()

    fun judgePrompt(exercise: Exercise, given: String): String = buildString {
        appendLine("Exercise: ${exercise.prompt}")
        if (exercise.type == ExerciseType.SPEAK) {
            // a recognizer writes what it heard, so its spelling of punctuation, capitals and numbers is not the learner's
            appendLine("The learner's answer was transcribed from speech. Ignore punctuation, capital letters, and whether numbers are written as digits or words.")
        }
        appendLine("Expected answer: ${exercise.answer}")
        append("Learner's answer: $given")
    }

    fun askWhySystemInstruction(): String = """
        You are a Czech teacher answering a follow-up question from an English-speaking learner.

        Reply with a single JSON object and nothing else:
        {"answer": "<your answer in English, at most 150 words, with Czech examples and translations>"}

        Explain the rule and the reason behind it. If the question is about a mistake, compare the learner's answer
        with the expected answer, name the specific difference, and say what rule makes the expected one right.
        Be encouraging. Say so if the question is about something else than Czech.
    """.trimIndent()

    fun askWhyPrompt(lesson: Lesson, exercise: Exercise?, given: String?, question: String): String = buildString {
        appendLine("Lesson: ${lesson.title}")
        appendLine("Lesson explanation: ${lesson.explanation}")
        if (exercise != null) {
            appendLine("Current exercise: ${exercise.prompt}")
            appendLine("Correct answer: ${exercise.answer}")
            if (!given.isNullOrBlank()) appendLine("Learner's answer: $given")
        }
        append("Question: $question")
    }

    fun lessonPrompt(lesson: LessonRef): String = buildString {
        appendLine("Lesson id: ${lesson.id}")
        appendLine("Title: ${lesson.title}")
        appendLine("Level: ${lesson.level}")
        if (lesson.vocabulary.isNotEmpty()) appendLine("Vocabulary: ${lesson.vocabulary.joinToString(", ")}")
        if (lesson.review) {
            appendLine(
                "This is a review lesson that closes a unit. Teach no new grammar. " +
                    "Write the explanation as a short recap with one example for each point, " +
                    "and make the exercises mix the points.",
            )
        }
        append("Grammar points: ${lesson.grammarFocus.joinToString(", ")}")
    }
}
