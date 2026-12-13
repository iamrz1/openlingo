package dev.openlingo.app.storage

import android.content.Context
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.storage.LessonCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** FileLessonCache stores each generated lesson as one JSON file in the app's private storage. */
class FileLessonCache(context: Context) : LessonCache {
    private val dir = File(context.filesDir, "lessons")
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun get(id: String): Lesson? = withContext(Dispatchers.IO) {
        val file = fileFor(id)
        if (!file.exists()) return@withContext null
        try {
            json.decodeFromString(Lesson.serializer(), file.readText())
        } catch (e: IllegalArgumentException) {
            // a file from an older lesson format is treated as a miss and regenerated
            null
        }
    }

    override suspend fun put(lesson: Lesson) {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val target = fileFor(lesson.id)
            // write to a temp file first so a crash cannot leave a half-written lesson behind
            val temp = File(dir, target.name + ".tmp")
            temp.writeText(json.encodeToString(Lesson.serializer(), lesson))
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
            }
        }
    }

    private fun fileFor(id: String) = File(dir, id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")
}
