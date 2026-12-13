package dev.openlingo.shared.storage

import dev.openlingo.shared.domain.Lesson

/** ApiKeyStore keeps the user's Gemini key. Implementations must store it encrypted. */
interface ApiKeyStore {
    suspend fun get(): String?
    suspend fun set(key: String)
    suspend fun clear()
}

/** LessonCache keeps generated lessons so each one is only paid for once. */
interface LessonCache {
    suspend fun get(id: String): Lesson?
    suspend fun put(lesson: Lesson)
}

interface SettingsStore {
    suspend fun selectedModel(): String
    suspend fun setSelectedModel(id: String)
}
