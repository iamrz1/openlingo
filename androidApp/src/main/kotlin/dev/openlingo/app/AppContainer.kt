package dev.openlingo.app

import android.content.Context
import dev.openlingo.app.storage.EncryptedApiKeyStore
import dev.openlingo.app.storage.FileAudioCache
import dev.openlingo.app.storage.FileLessonCache
import dev.openlingo.app.storage.PrefsModelListCache
import dev.openlingo.app.storage.PrefsProgressStore
import dev.openlingo.app.storage.PrefsReviewStore
import dev.openlingo.app.storage.PrefsStatsStore
import dev.openlingo.app.storage.PrefsSettingsStore
import dev.openlingo.app.sound.SoundPoolOutput
import dev.openlingo.shared.ai.AiProviders
import dev.openlingo.shared.ai.AiSession
import dev.openlingo.shared.ai.AiTutor
import dev.openlingo.shared.ai.GeminiProvider
import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.curriculum.CurriculumRepository
import dev.openlingo.shared.lesson.LessonRepository
import dev.openlingo.shared.progress.LearningTracker
import dev.openlingo.shared.progress.ProgressStore
import dev.openlingo.shared.progress.ReviewQueue
import dev.openlingo.shared.progress.Today
import dev.openlingo.shared.sound.SoundEffects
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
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

    /** today is the day on the phone, so a streak follows the learner's own midnight. */
    val today = Today { LocalDate.now().toEpochDay() }
    val reviewQueue = ReviewQueue(PrefsReviewStore(appContext))
    val tracker = LearningTracker(progressStore, PrefsStatsStore(appContext), reviewQueue, today)

    private val _dueReviews = MutableStateFlow(0)

    /** dueReviews is the number on the Review tab. Call [refreshDueReviews] after anything that can change it. */
    val dueReviews: StateFlow<Int> = _dueReviews.asStateFlow()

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
        settingsStore,
        SpeechService(providers, apiKeyStore, settingsStore, catalog, FileAudioCache(appContext)),
        AudioPlayer(),
        DeviceSpeaker(appContext),
    )
    val speechRecognizer: SpeechRecognizer = AndroidSpeechRecognizer(appContext)

    val models = ModelController(catalog, appScope, speechSynthesizer)

    private val soundOutput = SoundPoolOutput(appContext)

    /** sounds plays the short sounds of the exercises, if the learner has them on. */
    val sounds = SoundEffects(soundOutput, settingsStore)

    init {
        appScope.launch { catalog.restore() }
        appScope.launch { sounds.restore() }
        appScope.launch { soundOutput.prepare() }
        appScope.launch { refreshDueReviews() }
    }

    suspend fun refreshDueReviews() {
        _dueReviews.value = reviewQueue.counts(today.epochDay()).due
    }

    /** hasKey tells whether the selected provider has a saved key. */
    suspend fun hasKey(): Boolean = apiKeyStore.get(providers.get(settingsStore.selectedProvider()).id) != null
}
