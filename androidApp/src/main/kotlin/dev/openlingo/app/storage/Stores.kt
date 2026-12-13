package dev.openlingo.app.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dev.openlingo.shared.ai.GeminiModels
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** EncryptedApiKeyStore keeps the Gemini key in [EncryptedSharedPreferences], backed by the Android Keystore. */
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

    override suspend fun get(): String? = withContext(Dispatchers.IO) { prefs.getString(KEY, null) }

    override suspend fun set(key: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY, key).apply()
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "gemini_api_key"
    }
}

class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override suspend fun selectedModel(): String =
        withContext(Dispatchers.IO) { prefs.getString(MODEL, null) ?: GeminiModels.DEFAULT_ID }

    override suspend fun setSelectedModel(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(MODEL, id).apply()
    }

    private companion object {
        const val MODEL = "selected_gemini_model"
    }
}
