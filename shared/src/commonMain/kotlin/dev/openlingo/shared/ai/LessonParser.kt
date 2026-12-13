package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

/**
 * parseLesson decodes and validates the JSON text of a generated lesson.
 * It throws [GeminiException] with [GeminiFailure.MalformedResponse] if the text is unusable.
 */
fun parseLesson(raw: String): Lesson {
    val lesson = try {
        json.decodeFromString(Lesson.serializer(), stripFence(raw))
    } catch (e: IllegalArgumentException) {
        throw malformed("The lesson was not valid JSON.", e)
    }

    if (lesson.exercises.isEmpty()) throw malformed("The lesson has no exercises.")
    for (exercise in lesson.exercises) {
        if (exercise.answer.isBlank()) throw malformed("An exercise has no answer.")
        if (exercise.type == ExerciseType.MULTIPLE_CHOICE && exercise.answer !in exercise.choices) {
            throw malformed("A multiple choice exercise does not list its answer.")
        }
    }
    return lesson
}

private fun malformed(message: String, cause: Throwable? = null) =
    GeminiException(GeminiFailure.MalformedResponse, message, cause)
