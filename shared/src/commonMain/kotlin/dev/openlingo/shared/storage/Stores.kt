package dev.openlingo.shared.storage

/** ApiKeyStore keeps the user's Gemini key. Implementations must store it encrypted. */
interface ApiKeyStore {
    suspend fun get(): String?
    suspend fun set(key: String)
    suspend fun clear()
}

interface SettingsStore {
    suspend fun selectedModel(): String
    suspend fun setSelectedModel(id: String)
}
