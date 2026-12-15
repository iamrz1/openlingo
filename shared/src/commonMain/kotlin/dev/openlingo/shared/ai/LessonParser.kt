package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.Example
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.WordCard
import dev.openlingo.shared.lesson.WordCoverage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

// The shape the AI writes. extraWords are cards it added for words it used but had not planned.
@Serializable
private class RawLesson(
    val id: String,
    val title: String,
    val explanation: String,
    val exercises: List<Exercise>,
    val examples: List<Example> = emptyList(),
    val words: List<WordCard> = emptyList(),
    val extraWords: List<WordCard> = emptyList(),
)

@Serializable
private class RawWords(val words: List<WordCard> = emptyList())

/**
 * parseLesson decodes and validates the JSON text of a generated lesson.
 * It throws [AiException] with [AiFailure.MalformedResponse] if the text is unusable.
 * The lesson is marked as checked when its cards cover every word of its exercises.
 */
fun parseLesson(raw: String): Lesson {
    val parsed = try {
        json.decodeFromString(RawLesson.serializer(), stripFence(raw))
    } catch (e: IllegalArgumentException) {
        throw malformed("The lesson was not valid JSON.", e)
    }

    if (parsed.exercises.isEmpty()) throw malformed("The lesson has no exercises.")
    for (exercise in parsed.exercises) {
        if (exercise.answer.isBlank()) throw malformed("An exercise has no answer.")
        if (exercise.type == ExerciseType.MULTIPLE_CHOICE && exercise.answer !in exercise.choices) {
            throw malformed("A multiple choice exercise does not list its answer.")
        }
    }

    val lesson = Lesson(
        id = parsed.id,
        title = parsed.title,
        explanation = parsed.explanation,
        exercises = parsed.exercises,
        examples = parsed.examples,
        words = mergeWords(cleanCards(parsed.words), cleanCards(parsed.extraWords)),
    )
    return lesson.copy(wordsChecked = WordCoverage.missing(lesson).isEmpty())
}

/** parseWordCards decodes the reply of the call that fills in missing cards. */
fun parseWordCards(raw: String): List<WordCard> {
    val parsed = try {
        json.decodeFromString(RawWords.serializer(), stripFence(raw))
    } catch (e: IllegalArgumentException) {
        throw malformed("The word cards were not valid JSON.", e)
    }
    return cleanCards(parsed.words)
}

/** mergeWords adds the new cards. A card for a word that is already there adds its forms to that card instead. */
fun mergeWords(existing: List<WordCard>, added: List<WordCard>): List<WordCard> {
    val merged = existing.toMutableList()
    for (card in added) {
        val index = merged.indexOfFirst { sameWord(it, card) }
        if (index < 0) {
            merged += card
        } else {
            val old = merged[index]
            merged[index] = old.copy(forms = (old.forms + card.forms).distinctBy { it.trim().lowercase() })
        }
    }
    return merged
}

// a card needs a word and a meaning to be of any use
private fun cleanCards(cards: List<WordCard>) = cards.filter { it.cs.isNotBlank() && it.en.isNotBlank() }

private fun sameWord(a: WordCard, b: WordCard) = a.cs.trim().lowercase() == b.cs.trim().lowercase()

private fun malformed(message: String, cause: Throwable? = null) =
    AiException(AiFailure.MalformedResponse, message, cause)
