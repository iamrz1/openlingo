package dev.openlingo.shared.lesson

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson

/**
 * WordCoverage checks that every Czech word an exercise uses has a word card. A word counts as covered when it
 * is the dictionary form, the plural or one of the listed forms of a card, ignoring case and diacritics.
 */
object WordCoverage {
    // Tiny words and the present of být are met in the first lessons, and a card for each in every lesson would only be noise.
    private val tinyWords = setOf(
        "a", "i", "v", "ve", "na", "do", "z", "ze", "s", "se", "si", "k", "ke", "o", "u", "to", "ne",
        "je", "jsem", "jsi", "jsme", "jste", "jsou",
    )

    /** missing returns the words of the exercises that no card covers, in the order they are first used. */
    fun missing(lesson: Lesson): List<String> {
        val covered = lesson.words.flatMap { card ->
            tokens(card.cs) + tokens(card.plural) + card.forms.flatMap { tokens(it.substringBefore("(")) }
        }.map(AnswerChecker::stripDiacritics).toSet()

        return lesson.exercises
            .flatMap(::czechTexts)
            .flatMap(::tokens)
            .distinct()
            .filter { it !in tinyWords && AnswerChecker.stripDiacritics(it) !in covered }
    }

    /**
     * czechTexts returns the parts of an exercise that are Czech. English hints in brackets are left out,
     * and so are prompts that are only an instruction or an English sentence.
     */
    fun czechTexts(exercise: Exercise): List<String> = when (exercise.type) {
        ExerciseType.MULTIPLE_CHOICE -> listOf(withoutBrackets(exercise.prompt)) + exercise.choices
        ExerciseType.TRANSLATE_TO_ENGLISH -> listOf(withoutBrackets(exercise.prompt))
        ExerciseType.FILL_ENDING -> listOf(withoutBrackets(exercise.prompt), exercise.answer)
        ExerciseType.TRANSLATE_TO_CZECH, ExerciseType.LISTEN_AND_TYPE, ExerciseType.SPEAK -> listOf(exercise.answer)
    }

    /** tokens splits a text into lower case words. Digits, blanks and punctuation separate words and are dropped. */
    fun tokens(text: String): List<String> {
        val words = mutableListOf<String>()
        val current = StringBuilder()
        for (char in text) {
            if (char.isLetter()) {
                current.append(char)
            } else if (current.isNotEmpty()) {
                words += current.toString().lowercase()
                current.clear()
            }
        }
        if (current.isNotEmpty()) words += current.toString().lowercase()
        return words
    }

    private fun withoutBrackets(text: String): String {
        val kept = StringBuilder()
        var depth = 0
        for (char in text) {
            if (char == '(') {
                depth++
            } else if (char == ')') {
                if (depth > 0) depth--
            } else if (depth == 0) {
                kept.append(char)
            }
        }
        return kept.toString()
    }
}
