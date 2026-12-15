package dev.openlingo.shared.lesson

import dev.openlingo.shared.ai.AiSession
import dev.openlingo.shared.ai.PromptBuilder
import dev.openlingo.shared.ai.mergeWords
import dev.openlingo.shared.ai.parseLesson
import dev.openlingo.shared.ai.parseWordCards
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.storage.LessonCache

/** LessonRepository returns a lesson from the cache, or asks the AI to write it and caches the result. */
class LessonRepository(
    private val session: AiSession,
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

    /**
     * completeWords makes sure the cards cover the words of the exercises. Most lessons need no call, because the
     * lesson call already wrote the cards. When words are missing, or the lesson was cached before word cards,
     * one short call writes the missing cards, and the lesson is saved as checked so the check is not repeated.
     * It throws [dev.openlingo.shared.ai.AiException] if that call fails, and the check then runs again next time.
     */
    suspend fun completeWords(lesson: Lesson): Lesson {
        if (lesson.wordsChecked) return lesson

        val missing = WordCoverage.missing(lesson)
        if (missing.isEmpty()) return lesson.copy(wordsChecked = true).also { cache.put(it) }

        val raw = session.generateJson(PromptBuilder.wordsSystemInstruction(), PromptBuilder.wordsPrompt(lesson, missing))
        val completed = lesson.copy(words = mergeWords(lesson.words, parseWordCards(raw)), wordsChecked = true)
        cache.put(completed)
        return completed
    }
}
