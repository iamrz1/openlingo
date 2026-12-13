package dev.openlingo.shared.storage

import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.domain.Lesson

/** ApiKeyStore keeps one API key per provider. Implementations must store them encrypted. */
interface ApiKeyStore {
    suspend fun get(providerId: String): String?
    suspend fun set(providerId: String, key: String)
    suspend fun clear(providerId: String)
}

/** LessonCache keeps generated lessons so each one is only paid for once. */
interface LessonCache {
    suspend fun get(id: String): Lesson?
    suspend fun put(lesson: Lesson)
}

/** ModelListCache keeps the last model list a provider returned, so the picker still works offline. */
interface ModelListCache {
    suspend fun get(providerId: String): List<AiModel>?
    suspend fun put(providerId: String, models: List<AiModel>)
}

interface SettingsStore {
    /** selectedProvider returns the chosen provider id, or null if the user has not chosen one. */
    suspend fun selectedProvider(): String?
    suspend fun setSelectedProvider(id: String)

    /** selectedModel returns the model the user chose for a provider, or null if they have not. */
    suspend fun selectedModel(providerId: String): String?
    suspend fun setSelectedModel(providerId: String, modelId: String)
}
