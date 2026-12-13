package dev.openlingo.shared.lesson

import dev.openlingo.shared.FakeCache
import dev.openlingo.shared.FakeProvider
import dev.openlingo.shared.FakeKeyStore
import dev.openlingo.shared.LESSON_JSON
import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiFailure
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
        val gemini = FakeProvider(LESSON_JSON)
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
        val gemini = FakeProvider(LESSON_JSON)
        val repo = LessonRepository(session(gemini), FakeCache())

        repo.load(ref)
        repo.load(ref)

        assertEquals(1, gemini.calls.size)
    }

    @Test
    fun forceRefreshWritesANewVersion() = runTest {
        val gemini = FakeProvider(LESSON_JSON, LESSON_JSON.replace("Být means to be.", "New text."))
        val repo = LessonRepository(session(gemini), FakeCache())

        repo.load(ref)
        val refreshed = repo.load(ref, forceRefresh = true)

        assertEquals("New text.", refreshed.explanation)
        assertEquals("New text.", repo.load(ref).explanation)
        assertEquals(2, gemini.calls.size)
    }

    @Test
    fun withoutAKeyItFailsBeforeCallingTheProvider() = runTest {
        val gemini = FakeProvider()
        val repo = LessonRepository(session(gemini, keys = FakeKeyStore(key = null)), FakeCache())

        val e = assertFailsWith<AiException> { repo.load(ref) }

        assertEquals(AiFailure.MissingKey, e.reason)
        assertEquals(0, gemini.calls.size)
    }

    @Test
    fun anUnusableLessonIsNotCached() = runTest {
        val cache = FakeCache()
        val repo = LessonRepository(session(FakeProvider("not json")), cache)

        assertFailsWith<AiException> { repo.load(ref) }

        assertTrue(cache.lessons.isEmpty())
    }
}
