package dev.openlingo.shared.storage

import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.voice.AudioClip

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

/** AudioCache keeps synthesized speech so a phrase is only paid for once and plays again without a network. */
interface AudioCache {
    suspend fun get(key: String): AudioClip?
    suspend fun put(key: String, clip: AudioClip)
}

interface SettingsStore {
    /** selectedProvider returns the chosen provider id, or null if the user has not chosen one. */
    suspend fun selectedProvider(): String?
    suspend fun setSelectedProvider(id: String)

    /** selectedModel returns the model the user chose for a provider, or null if they have not. */
    suspend fun selectedModel(providerId: String): String?
    suspend fun setSelectedModel(providerId: String, modelId: String)

    /** selectedSpeechModel returns the voice model the user chose for a provider, or null if they have not. */
    suspend fun selectedSpeechModel(providerId: String): String?
    suspend fun setSelectedSpeechModel(providerId: String, modelId: String)

    /** selectedVoice returns the voice the learner chose for a provider, or null if they have not. */
    suspend fun selectedVoice(providerId: String): String?
    suspend fun setSelectedVoice(providerId: String, voice: String)

    /**
     * aiVoiceEnabled tells whether lessons read aloud with the AI voice. It is off until the learner turns it on, so the
     * phone's voice is used and no AI credits are spent on speech.
     */
    suspend fun aiVoiceEnabled(): Boolean
    suspend fun setAiVoiceEnabled(on: Boolean)

    /** soundEffectsEnabled tells whether the sounds of the exercises are on. They are on until the learner turns them off. */
    suspend fun soundEffectsEnabled(): Boolean
    suspend fun setSoundEffectsEnabled(on: Boolean)
}
