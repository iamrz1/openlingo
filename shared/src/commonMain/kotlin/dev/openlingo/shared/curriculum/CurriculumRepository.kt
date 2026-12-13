package dev.openlingo.shared.curriculum

import dev.openlingo.shared.domain.Curriculum
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

/** parseCurriculum decodes the contents of `curriculum.json`. */
fun parseCurriculum(raw: String): Curriculum = json.decodeFromString(Curriculum.serializer(), raw)

/** CurriculumRepository loads the curriculum once and keeps it in memory. */
class CurriculumRepository(private val readJson: suspend () -> String) {
    private var cached: Curriculum? = null

    suspend fun load(): Curriculum = cached ?: parseCurriculum(readJson()).also { cached = it }
}
