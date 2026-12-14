package dev.openlingo.shared.ai

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.Lesson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Judgement says whether an answer is acceptable and, if so, whether it is also perfect. */
data class Judgement(val acceptable: Boolean, val explanation: String, val perfect: Boolean = true)

/** Tutor is the AI side of practice: it judges answers that do not match and answers follow-up questions. */
interface Tutor {
    suspend fun judge(exercise: Exercise, given: String): Judgement

    /** askWhy answers a question about the lesson. [given] is the learner's answer, so a mistake can be explained. */
    suspend fun askWhy(lesson: Lesson, exercise: Exercise?, given: String?, question: String): String
}

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private class JudgementDto(val acceptable: Boolean, val explanation: String = "", val perfect: Boolean = true)

@Serializable
private class AnswerDto(val answer: String)

class AiTutor(private val session: AiSession) : Tutor {
    override suspend fun judge(exercise: Exercise, given: String): Judgement {
        val raw = session.generateJson(PromptBuilder.judgeSystemInstruction(), PromptBuilder.judgePrompt(exercise, given))
        val dto = decode(JudgementDto.serializer(), raw)
        return Judgement(dto.acceptable, dto.explanation, dto.perfect)
    }

    override suspend fun askWhy(lesson: Lesson, exercise: Exercise?, given: String?, question: String): String {
        val raw = session.generateJson(
            PromptBuilder.askWhySystemInstruction(),
            PromptBuilder.askWhyPrompt(lesson, exercise, given, question),
        )
        return decode(AnswerDto.serializer(), raw).answer.ifBlank {
            throw AiException(AiFailure.MalformedResponse, "The AI returned an empty answer.")
        }
    }

    private fun <T> decode(serializer: kotlinx.serialization.KSerializer<T>, raw: String): T =
        try {
            json.decodeFromString(serializer, stripFence(raw))
        } catch (e: IllegalArgumentException) {
            throw AiException(AiFailure.MalformedResponse, "The AI returned an answer the app could not read.", e)
        }
}

// models sometimes wrap JSON in a markdown fence even when asked for plain JSON
internal fun stripFence(raw: String): String =
    raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
