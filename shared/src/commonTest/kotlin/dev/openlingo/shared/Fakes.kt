package dev.openlingo.shared

import dev.openlingo.shared.ai.AiException
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.ai.AiProvider
import dev.openlingo.shared.ai.AiProviders
import dev.openlingo.shared.ai.AiSession
import dev.openlingo.shared.ai.Judgement
import dev.openlingo.shared.ai.KeyHelp
import dev.openlingo.shared.ai.ModelCatalog
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.AudioCache
import dev.openlingo.shared.storage.LessonCache
import dev.openlingo.shared.storage.ModelListCache
import dev.openlingo.shared.progress.LearningStats
import dev.openlingo.shared.progress.ProgressStore
import dev.openlingo.shared.progress.ReviewItem
import dev.openlingo.shared.progress.ReviewStore
import dev.openlingo.shared.progress.StatsStore
import dev.openlingo.shared.progress.Today
import dev.openlingo.shared.storage.SettingsStore
import dev.openlingo.shared.voice.AudioClip

const val FAKE_PROVIDER = "fake"

/** FakeKeyStore starts with a key for the fake provider. Pass key = null for a user who has not added one. */
class FakeKeyStore(key: String? = "key") : ApiKeyStore {
    private val keys = mutableMapOf<String, String>().apply { if (key != null) put(FAKE_PROVIDER, key) }
    override suspend fun get(providerId: String) = keys[providerId]
    override suspend fun set(providerId: String, key: String) { keys[providerId] = key }
    override suspend fun clear(providerId: String) { keys.remove(providerId) }
}

/**
 * FakeSettings starts with "test-model" and "test-voice" chosen for the fake provider.
 * Pass null for no choice yet.
 */
class FakeSettings(model: String? = "test-model", speechModel: String? = "test-voice") : SettingsStore {
    private var provider: String? = null
    private val models = mutableMapOf<String, String>().apply { if (model != null) put(FAKE_PROVIDER, model) }
    private val speechModels = mutableMapOf<String, String>().apply { if (speechModel != null) put(FAKE_PROVIDER, speechModel) }
    private val voices = mutableMapOf<String, String>()
    override suspend fun selectedProvider() = provider
    override suspend fun setSelectedProvider(id: String) { provider = id }
    override suspend fun selectedModel(providerId: String) = models[providerId]
    override suspend fun setSelectedModel(providerId: String, modelId: String) { models[providerId] = modelId }
    override suspend fun selectedSpeechModel(providerId: String) = speechModels[providerId]
    override suspend fun setSelectedSpeechModel(providerId: String, modelId: String) { speechModels[providerId] = modelId }
    override suspend fun selectedVoice(providerId: String) = voices[providerId]
    override suspend fun setSelectedVoice(providerId: String, voice: String) { voices[providerId] = voice }

    var aiVoice = false
    override suspend fun aiVoiceEnabled() = aiVoice
    override suspend fun setAiVoiceEnabled(on: Boolean) { aiVoice = on }

    var soundEffects = true
    override suspend fun soundEffectsEnabled() = soundEffects
    override suspend fun setSoundEffectsEnabled(on: Boolean) { soundEffects = on }
}

class FakeAudioCache : AudioCache {
    val clips = mutableMapOf<String, AudioClip>()
    override suspend fun get(key: String) = clips[key]
    override suspend fun put(key: String, clip: AudioClip) { clips[key] = clip }
}

class FakeProgressStore : ProgressStore {
    val done = mutableSetOf<String>()
    override suspend fun completed(): Set<String> = done.toSet()
    override suspend fun markCompleted(lessonId: String) { done += lessonId }
}

class FakeStatsStore(var stats: LearningStats = LearningStats()) : StatsStore {
    override suspend fun load() = stats
    override suspend fun save(stats: LearningStats) { this.stats = stats }
}

class FakeReviewStore(var items: List<ReviewItem> = emptyList()) : ReviewStore {
    override suspend fun load() = items
    override suspend fun save(items: List<ReviewItem>) { this.items = items }
}

/** FixedToday is a day the test controls. */
class FixedToday(var day: Long = 20_000) : Today {
    override fun epochDay() = day
}

class FakeCache : LessonCache {
    val lessons = mutableMapOf<String, Lesson>()
    override suspend fun get(id: String) = lessons[id]
    override suspend fun put(lesson: Lesson) { lessons[lesson.id] = lesson }
}

class FakeModelCache : ModelListCache {
    val lists = mutableMapOf<String, List<AiModel>>()
    override suspend fun get(providerId: String) = lists[providerId]
    override suspend fun put(providerId: String, models: List<AiModel>) { lists[providerId] = models }
}

/**
 * FakeProvider answers every generateJson call with the next queued reply, or throws it if it is an exception.
 * [models] is what listModels returns, and [listFailure] makes listModels throw.
 */
class FakeProvider(vararg replies: Any) : AiProvider {
    private val queue = replies.toMutableList()
    val calls = mutableListOf<Call>()
    var listCalls = 0
    var models: List<AiModel> = listOf(AiModel("test-model", "Test model"))
    var speechModels: List<AiModel> = emptyList()
    var listFailure: AiException? = null
    var clip = AudioClip(byteArrayOf(1, 2, 3, 4), 24_000)
    var synthFailure: AiException? = null
    val spoken = mutableListOf<String>()

    override val id = FAKE_PROVIDER
    override val name = "Fake AI"
    override val supportsSpeech = true
    override val voices = listOf("Voice A", "Voice B")
    override val defaultVoice = "Voice A"
    override val keyHelp = KeyHelp("https://example.test/keys", listOf("Create a key."))

    data class Call(val apiKey: String, val modelId: String, val system: String, val prompt: String)

    override suspend fun validateKey(apiKey: String) = Unit

    override suspend fun listModels(apiKey: String): List<AiModel> {
        listCalls++
        listFailure?.let { throw it }
        return models + speechModels
    }

    override suspend fun synthesize(apiKey: String, modelId: String, voice: String?, text: String): AudioClip {
        spoken += "$modelId/$voice:$text"
        synthFailure?.let { throw it }
        return clip
    }

    override suspend fun generateJson(apiKey: String, modelId: String, systemInstruction: String, prompt: String): String {
        calls += Call(apiKey, modelId, systemInstruction, prompt)
        return when (val reply = queue.removeAt(0)) {
            is AiException -> throw reply
            else -> reply as String
        }
    }

    override fun defaultModel(models: List<AiModel>) = models.firstOrNull()

    override fun defaultSpeechModel(models: List<AiModel>) = models.firstOrNull()
}

fun catalog(
    provider: AiProvider,
    keys: ApiKeyStore = FakeKeyStore(),
    settings: SettingsStore = FakeSettings(),
    cache: ModelListCache = FakeModelCache(),
) = ModelCatalog(AiProviders(listOf(provider)), keys, settings, cache)

fun session(
    provider: AiProvider,
    keys: ApiKeyStore = FakeKeyStore(),
    settings: SettingsStore = FakeSettings(),
): AiSession {
    val providers = AiProviders(listOf(provider))
    return AiSession(providers, keys, settings, ModelCatalog(providers, keys, settings, FakeModelCache()))
}

class FakeTutor(private val judgement: Any = Judgement(false, "No.")) : Tutor {
    var judged = 0
    override suspend fun judge(exercise: Exercise, given: String): Judgement {
        judged++
        if (judgement is AiException) throw judgement
        return judgement as Judgement
    }

    var askedWith: Triple<Exercise?, String?, String>? = null

    override suspend fun askWhy(lesson: Lesson, exercise: Exercise?, given: String?, question: String): String {
        askedWith = Triple(exercise, given, question)
        return "Because."
    }
}

const val LESSON_JSON = """
{
  "id": "model-id",
  "title": "Model title",
  "explanation": "Být means to be.",
  "exercises": [
    {
      "type": "MULTIPLE_CHOICE",
      "prompt": "Ona ___ doma.",
      "choices": ["jsem", "jsi", "je", "jsou"],
      "answer": "je",
      "explanation": "Third person singular."
    },
    {
      "type": "TRANSLATE_TO_CZECH",
      "prompt": "I am at home.",
      "answer": "Jsem doma.",
      "explanation": "First person singular of být is jsem."
    }
  ]
}
"""
