package dev.openlingo.app.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.progress.LearningStats
import dev.openlingo.shared.progress.ProgressStore
import dev.openlingo.shared.progress.ReviewItem
import dev.openlingo.shared.progress.ReviewStore
import dev.openlingo.shared.progress.StatsStore
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.ModelListCache
import dev.openlingo.shared.storage.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** EncryptedApiKeyStore keeps the API keys in [EncryptedSharedPreferences], backed by the Android Keystore. */
class EncryptedApiKeyStore(private val context: Context) : ApiKeyStore {
    // creating the master key touches the Keystore, so it happens lazily and off the main thread
    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override suspend fun get(providerId: String): String? =
        withContext(Dispatchers.IO) { prefs.getString(name(providerId), null) }

    override suspend fun set(providerId: String, key: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(name(providerId), key).apply()
    }

    override suspend fun clear(providerId: String) = withContext(Dispatchers.IO) {
        prefs.edit().remove(name(providerId)).apply()
    }

    private fun name(providerId: String) = "api_key_$providerId"
}

class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override suspend fun selectedProvider(): String? =
        withContext(Dispatchers.IO) { prefs.getString(PROVIDER, null) }

    override suspend fun setSelectedProvider(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(PROVIDER, id).apply()
    }

    override suspend fun selectedModel(providerId: String): String? =
        withContext(Dispatchers.IO) { prefs.getString("model_$providerId", null) }

    override suspend fun setSelectedModel(providerId: String, modelId: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString("model_$providerId", modelId).apply()
    }

    override suspend fun selectedSpeechModel(providerId: String): String? =
        withContext(Dispatchers.IO) { prefs.getString("speech_model_$providerId", null) }

    override suspend fun setSelectedSpeechModel(providerId: String, modelId: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString("speech_model_$providerId", modelId).apply()
    }

    override suspend fun selectedVoice(providerId: String): String? =
        withContext(Dispatchers.IO) { prefs.getString("voice_$providerId", null) }

    override suspend fun setSelectedVoice(providerId: String, voice: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString("voice_$providerId", voice).apply()
    }

    override suspend fun aiVoiceEnabled(): Boolean =
        withContext(Dispatchers.IO) { prefs.getBoolean(AI_VOICE, false) }

    override suspend fun setAiVoiceEnabled(on: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(AI_VOICE, on).apply()
    }

    override suspend fun soundEffectsEnabled(): Boolean =
        withContext(Dispatchers.IO) { prefs.getBoolean(SOUND_EFFECTS, true) }

    override suspend fun setSoundEffectsEnabled(on: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(SOUND_EFFECTS, on).apply()
    }

    private companion object {
        const val PROVIDER = "selected_provider"
        const val SOUND_EFFECTS = "sound_effects"
        const val AI_VOICE = "ai_voice"
    }
}

/** PrefsModelListCache keeps each provider's last model list as JSON. */
class PrefsModelListCache(context: Context) : ModelListCache {
    private val prefs = context.getSharedPreferences("model_lists", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(AiModel.serializer())

    override suspend fun get(providerId: String): List<AiModel>? = withContext(Dispatchers.IO) {
        val raw = prefs.getString(providerId, null) ?: return@withContext null
        try {
            json.decodeFromString(serializer, raw)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    override suspend fun put(providerId: String, models: List<AiModel>) {
        withContext(Dispatchers.IO) {
            prefs.edit().putString(providerId, json.encodeToString(serializer, models)).apply()
        }
    }
}

/** PrefsProgressStore keeps the ids of the finished lessons. */
class PrefsProgressStore(context: Context) : ProgressStore {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)

    override suspend fun completed(): Set<String> =
        withContext(Dispatchers.IO) { prefs.getStringSet(KEY, emptySet()).orEmpty().toSet() }

    override suspend fun markCompleted(lessonId: String) = withContext(Dispatchers.IO) {
        // getStringSet returns the live set, which must not be changed, so a new set is saved
        prefs.edit().putStringSet(KEY, prefs.getStringSet(KEY, emptySet()).orEmpty() + lessonId).apply()
    }

    private companion object {
        const val KEY = "completed_lessons"
    }
}

/** PrefsStatsStore keeps the XP, the practice days and the best scores as one JSON text. */
class PrefsStatsStore(context: Context) : StatsStore {
    private val prefs = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): LearningStats = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY, null) ?: return@withContext LearningStats()
        try {
            json.decodeFromString(LearningStats.serializer(), raw)
        } catch (e: IllegalArgumentException) {
            LearningStats()
        }
    }

    override suspend fun save(stats: LearningStats) {
        withContext(Dispatchers.IO) {
            prefs.edit().putString(KEY, json.encodeToString(LearningStats.serializer(), stats)).apply()
        }
    }

    private companion object {
        const val KEY = "stats"
    }
}

/** PrefsReviewStore keeps the mistakes that are waiting to be reviewed as one JSON text. */
class PrefsReviewStore(context: Context) : ReviewStore {
    private val prefs = context.getSharedPreferences("review", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(ReviewItem.serializer())

    override suspend fun load(): List<ReviewItem> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY, null) ?: return@withContext emptyList()
        try {
            json.decodeFromString(serializer, raw)
        } catch (e: IllegalArgumentException) {
            emptyList()
        }
    }

    override suspend fun save(items: List<ReviewItem>) {
        withContext(Dispatchers.IO) {
            prefs.edit().putString(KEY, json.encodeToString(serializer, items)).apply()
        }
    }

    private companion object {
        const val KEY = "items"
    }
}
