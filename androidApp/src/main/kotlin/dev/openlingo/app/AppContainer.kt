package dev.openlingo.app

import android.content.Context
import dev.openlingo.app.storage.EncryptedApiKeyStore
import dev.openlingo.app.storage.FileLessonCache
import dev.openlingo.app.storage.PrefsSettingsStore
import dev.openlingo.shared.ai.GeminiClient
import dev.openlingo.shared.ai.GeminiSession
import dev.openlingo.shared.ai.GeminiTutor
import dev.openlingo.shared.ai.KtorGeminiClient
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.curriculum.CurriculumRepository
import dev.openlingo.shared.lesson.LessonRepository
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore
import dev.openlingo.shared.voice.NoOpSpeechRecognizer
import dev.openlingo.shared.voice.NoOpSpeechSynthesizer
import dev.openlingo.shared.voice.SpeechRecognizer
import dev.openlingo.shared.voice.SpeechSynthesizer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** AppContainer wires the app's dependencies by hand. It is small enough that a DI framework is not needed yet. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val apiKeyStore: ApiKeyStore = EncryptedApiKeyStore(appContext)
    val settingsStore: SettingsStore = PrefsSettingsStore(appContext)

    val geminiClient: GeminiClient = KtorGeminiClient(
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 60_000
            }
        },
    )

    private val geminiSession = GeminiSession(geminiClient, apiKeyStore, settingsStore)

    val lessonRepository = LessonRepository(geminiSession, FileLessonCache(appContext))
    val tutor: Tutor = GeminiTutor(geminiSession)

    val curriculum = CurriculumRepository {
        withContext(Dispatchers.IO) {
            appContext.assets.open("curriculum.json").bufferedReader().use { it.readText() }
        }
    }

    // replaced by real implementations in phase 2
    val speechSynthesizer: SpeechSynthesizer = NoOpSpeechSynthesizer
    val speechRecognizer: SpeechRecognizer = NoOpSpeechRecognizer
}
