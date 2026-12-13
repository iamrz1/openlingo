package dev.openlingo.shared.lesson

import dev.openlingo.shared.ai.GeminiSession
import dev.openlingo.shared.ai.PromptBuilder
import dev.openlingo.shared.ai.parseLesson
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.storage.LessonCache

/** LessonRepository returns a lesson from the cache, or asks Gemini to write it and caches the result. */
class LessonRepository(
    private val session: GeminiSession,
    private val cache: LessonCache,
) {
    suspend fun load(ref: LessonRef, forceRefresh: Boolean = false): Lesson {
        if (!forceRefresh) cache.get(ref.id)?.let { return it }

        val raw = session.generateJson(PromptBuilder.lessonSystemInstruction(), PromptBuilder.lessonPrompt(ref))
        // the curriculum owns the id and title, so a model that drifts from them cannot break the cache key
        val lesson = parseLesson(raw).copy(id = ref.id, title = ref.title)
        cache.put(lesson)
        return lesson
    }
}
