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
import dev.openlingo.shared.storage.LessonCache
import dev.openlingo.shared.storage.ModelListCache
import dev.openlingo.shared.storage.SettingsStore

const val FAKE_PROVIDER = "fake"

/** FakeKeyStore starts with a key for the fake provider. Pass key = null for a user who has not added one. */
class FakeKeyStore(key: String? = "key") : ApiKeyStore {
    private val keys = mutableMapOf<String, String>().apply { if (key != null) put(FAKE_PROVIDER, key) }
    override suspend fun get(providerId: String) = keys[providerId]
    override suspend fun set(providerId: String, key: String) { keys[providerId] = key }
    override suspend fun clear(providerId: String) { keys.remove(providerId) }
}

/** FakeSettings starts with "test-model" chosen for the fake provider. Pass model = null for no choice yet. */
class FakeSettings(model: String? = "test-model") : SettingsStore {
    private var provider: String? = null
    private val models = mutableMapOf<String, String>().apply { if (model != null) put(FAKE_PROVIDER, model) }
    override suspend fun selectedProvider() = provider
    override suspend fun setSelectedProvider(id: String) { provider = id }
    override suspend fun selectedModel(providerId: String) = models[providerId]
    override suspend fun setSelectedModel(providerId: String, modelId: String) { models[providerId] = modelId }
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
    var listFailure: AiException? = null

    override val id = FAKE_PROVIDER
    override val name = "Fake AI"
    override val keyHelp = KeyHelp("https://example.test/keys", listOf("Create a key."))

    data class Call(val apiKey: String, val modelId: String, val system: String, val prompt: String)

    override suspend fun validateKey(apiKey: String) = Unit

    override suspend fun listModels(apiKey: String): List<AiModel> {
        listCalls++
        listFailure?.let { throw it }
        return models
    }

    override suspend fun generateJson(apiKey: String, modelId: String, systemInstruction: String, prompt: String): String {
        calls += Call(apiKey, modelId, systemInstruction, prompt)
        return when (val reply = queue.removeAt(0)) {
            is AiException -> throw reply
            else -> reply as String
        }
    }

    override fun defaultModel(models: List<AiModel>) = models.firstOrNull()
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

    override suspend fun askWhy(lesson: Lesson, exercise: Exercise?, question: String) = "Because."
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
