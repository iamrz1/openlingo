package dev.openlingo.app

import android.content.Context
import dev.openlingo.app.storage.EncryptedApiKeyStore
import dev.openlingo.app.storage.FileAudioCache
import dev.openlingo.app.storage.FileLessonCache
import dev.openlingo.app.storage.PrefsModelListCache
import dev.openlingo.app.storage.PrefsProgressStore
import dev.openlingo.app.storage.PrefsSettingsStore
import dev.openlingo.shared.ai.AiProviders
import dev.openlingo.shared.ai.AiSession
import dev.openlingo.shared.ai.AiTutor
import dev.openlingo.shared.ai.GeminiProvider
import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.curriculum.CurriculumRepository
import dev.openlingo.shared.lesson.LessonRepository
import dev.openlingo.shared.progress.ProgressStore
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.SettingsStore
import dev.openlingo.app.voice.AndroidSpeechRecognizer
import dev.openlingo.app.voice.AndroidSpeechSynthesizer
import dev.openlingo.app.voice.AudioPlayer
import dev.openlingo.app.voice.DeviceSpeaker
import dev.openlingo.shared.voice.SpeechRecognizer
import dev.openlingo.shared.voice.SpeechService
import dev.openlingo.shared.voice.SpeechSynthesizer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** AppContainer wires the app's dependencies by hand. It is small enough that a DI framework is not needed yet. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val apiKeyStore: ApiKeyStore = EncryptedApiKeyStore(appContext)
    val settingsStore: SettingsStore = PrefsSettingsStore(appContext)
    val progressStore: ProgressStore = PrefsProgressStore(appContext)

    // Add a provider here to let the user bring a key for another AI service.
    val providers = AiProviders(
        listOf(
            GeminiProvider(
                HttpClient(OkHttp) {
                    install(HttpTimeout) {
                        connectTimeoutMillis = 15_000
                        requestTimeoutMillis = 60_000
                    }
                },
            ),
        ),
    )

    private val catalog = ModelCatalog(providers, apiKeyStore, settingsStore, PrefsModelListCache(appContext))

    private val aiSession = AiSession(providers, apiKeyStore, settingsStore, catalog)

    val lessonRepository = LessonRepository(aiSession, FileLessonCache(appContext))
    val tutor: Tutor = AiTutor(aiSession)

    val curriculum = CurriculumRepository {
        withContext(Dispatchers.IO) {
            appContext.assets.open("curriculum.json").bufferedReader().use { it.readText() }
        }
    }

    val speechSynthesizer: SpeechSynthesizer = AndroidSpeechSynthesizer(
        SpeechService(providers, apiKeyStore, settingsStore, catalog, FileAudioCache(appContext)),
        AudioPlayer(),
        DeviceSpeaker(appContext),
    )
    val speechRecognizer: SpeechRecognizer = AndroidSpeechRecognizer(appContext)

    val models = ModelController(catalog, appScope, speechSynthesizer)

    init {
        appScope.launch { catalog.restore() }
    }

    /** hasKey tells whether the selected provider has a saved key. */
    suspend fun hasKey(): Boolean = apiKeyStore.get(providers.get(settingsStore.selectedProvider()).id) != null
}
