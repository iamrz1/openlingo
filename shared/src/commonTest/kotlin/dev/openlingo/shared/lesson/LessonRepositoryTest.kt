package dev.openlingo.shared.lesson

import dev.openlingo.shared.FakeCache
import dev.openlingo.shared.FakeGemini
import dev.openlingo.shared.FakeKeyStore
import dev.openlingo.shared.LESSON_JSON
import dev.openlingo.shared.ai.GeminiException
import dev.openlingo.shared.ai.GeminiFailure
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.session
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LessonRepositoryTest {
    private val ref = LessonRef("u1-byt", "The verb být", "A1", listOf("present tense of být"))

    @Test
    fun generatesAndCachesALesson() = runTest {
        val gemini = FakeGemini(LESSON_JSON)
        val cache = FakeCache()
        val repo = LessonRepository(session(gemini), cache)

        val lesson = repo.load(ref)

        assertEquals("u1-byt", lesson.id, "the curriculum id wins over the model's id")
        assertEquals("The verb být", lesson.title)
        assertEquals(2, lesson.exercises.size)
        assertEquals(lesson, cache.lessons["u1-byt"])
        assertEquals("key", gemini.calls.single().apiKey)
        assertEquals("test-model", gemini.calls.single().modelId)
        assertTrue(gemini.calls.single().prompt.contains("present tense of být"))
    }

    @Test
    fun secondLoadComesFromTheCache() = runTest {
        val gemini = FakeGemini(LESSON_JSON)
        val repo = LessonRepository(session(gemini), FakeCache())

        repo.load(ref)
        repo.load(ref)

        assertEquals(1, gemini.calls.size)
    }

    @Test
    fun forceRefreshWritesANewVersion() = runTest {
        val gemini = FakeGemini(LESSON_JSON, LESSON_JSON.replace("Být means to be.", "New text."))
        val repo = LessonRepository(session(gemini), FakeCache())

        repo.load(ref)
        val refreshed = repo.load(ref, forceRefresh = true)

        assertEquals("New text.", refreshed.explanation)
        assertEquals("New text.", repo.load(ref).explanation)
        assertEquals(2, gemini.calls.size)
    }

    @Test
    fun withoutAKeyItFailsBeforeCallingGemini() = runTest {
        val gemini = FakeGemini()
        val repo = LessonRepository(session(gemini, keys = FakeKeyStore(key = null)), FakeCache())

        val e = assertFailsWith<GeminiException> { repo.load(ref) }

        assertEquals(GeminiFailure.MissingKey, e.reason)
        assertEquals(0, gemini.calls.size)
    }

    @Test
    fun anUnusableLessonIsNotCached() = runTest {
        val cache = FakeCache()
        val repo = LessonRepository(session(FakeGemini("not json")), cache)

        assertFailsWith<GeminiException> { repo.load(ref) }

        assertTrue(cache.lessons.isEmpty())
    }
}
