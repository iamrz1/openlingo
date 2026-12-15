package dev.openlingo.shared.progress

import dev.openlingo.shared.domain.Curriculum
import dev.openlingo.shared.domain.CourseUnit
import dev.openlingo.shared.domain.LessonRef

/** ProgressStore remembers which lessons the learner has finished. */
interface ProgressStore {
    suspend fun completed(): Set<String>
    suspend fun markCompleted(lessonId: String)
}

enum class NodeState {
    DONE,

    /** The first lesson that is not done yet. The path points at it. */
    CURRENT,

    /** Not done, and not the next one. Every lesson stays open, so the learner can jump ahead. */
    OPEN,
}

data class PathNode(val lesson: LessonRef, val state: NodeState)

data class PathUnit(val unit: CourseUnit, val nodes: List<PathNode>) {
    val complete: Boolean get() = nodes.all { it.state == NodeState.DONE }
}

/** buildPath marks every lesson of the curriculum as done, current or open. */
fun buildPath(curriculum: Curriculum, completed: Set<String>): List<PathUnit> {
    val current = curriculum.units.asSequence()
        .flatMap { it.lessons.asSequence() }
        .firstOrNull { it.id !in completed }
        ?.id

    return curriculum.units.map { unit ->
        PathUnit(
            unit,
            unit.lessons.map { lesson ->
                PathNode(
                    lesson,
                    when {
                        lesson.id in completed -> NodeState.DONE
                        lesson.id == current -> NodeState.CURRENT
                        else -> NodeState.OPEN
                    },
                )
            },
        )
    }
}

/**
 * completesUnit tells whether finishing [lessonId] makes its unit complete for the first time: every other lesson of the
 * unit is done already and this one was not. Finishing a lesson again, or one that leaves a lesson open, does not.
 */
fun completesUnit(curriculum: Curriculum, completedBefore: Set<String>, lessonId: String): Boolean {
    if (lessonId in completedBefore) return false
    val unit = curriculum.units.firstOrNull { u -> u.lessons.any { it.id == lessonId } } ?: return false
    return unit.lessons.all { it.id == lessonId || it.id in completedBefore }
}
