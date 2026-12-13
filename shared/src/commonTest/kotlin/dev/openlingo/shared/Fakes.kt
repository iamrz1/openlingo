package dev.openlingo.shared

import dev.openlingo.shared.ai.GeminiClient
import dev.openlingo.shared.ai.GeminiException
import dev.openlingo.shared.ai.GeminiSession
import dev.openlingo.shared.ai.Judgement
import dev.openlingo.shared.ai.Tutor
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.storage.ApiKeyStore
import dev.openlingo.shared.storage.LessonCache
import dev.openlingo.shared.storage.SettingsStore

class FakeKeyStore(private var key: String? = "key") : ApiKeyStore {
    override suspend fun get() = key
    override suspend fun set(key: String) { this.key = key }
    override suspend fun clear() { key = null }
}

class FakeSettings(private var model: String = "test-model") : SettingsStore {
    override suspend fun selectedModel() = model
    override suspend fun setSelectedModel(id: String) { model = id }
}

class FakeCache : LessonCache {
    val lessons = mutableMapOf<String, Lesson>()
    override suspend fun get(id: String) = lessons[id]
    override suspend fun put(lesson: Lesson) { lessons[lesson.id] = lesson }
}

/** FakeGemini answers every call with the next queued reply, or throws it if it is an exception. */
class FakeGemini(vararg replies: Any) : GeminiClient {
    private val queue = replies.toMutableList()
    val calls = mutableListOf<Call>()

    data class Call(val apiKey: String, val modelId: String, val system: String, val prompt: String)

    override suspend fun validateApiKey(apiKey: String) = Unit

    override suspend fun generateJson(apiKey: String, modelId: String, systemInstruction: String, prompt: String): String {
        calls += Call(apiKey, modelId, systemInstruction, prompt)
        return when (val reply = queue.removeAt(0)) {
            is GeminiException -> throw reply
            else -> reply as String
        }
    }
}

fun session(gemini: GeminiClient, keys: ApiKeyStore = FakeKeyStore(), settings: SettingsStore = FakeSettings()) =
    GeminiSession(gemini, keys, settings)

class FakeTutor(private val judgement: Any = Judgement(false, "No.")) : Tutor {
    var judged = 0
    override suspend fun judge(exercise: Exercise, given: String): Judgement {
        judged++
        if (judgement is GeminiException) throw judgement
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
