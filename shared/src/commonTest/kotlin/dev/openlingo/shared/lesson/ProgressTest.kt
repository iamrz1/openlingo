package dev.openlingo.shared.lesson

import dev.openlingo.shared.domain.CourseUnit
import dev.openlingo.shared.domain.Curriculum
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.progress.NodeState
import dev.openlingo.shared.progress.buildPath
import dev.openlingo.shared.progress.completesUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressTest {
    private fun lesson(id: String) = LessonRef(id, id)

    private val curriculum = Curriculum(
        listOf(
            CourseUnit("u1", "One", "", listOf(lesson("a"), lesson("b"))),
            CourseUnit("u2", "Two", "", listOf(lesson("c"), lesson("d"))),
        ),
    )

    private fun states(completed: Set<String>) =
        buildPath(curriculum, completed).flatMap { unit -> unit.nodes.map { it.lesson.id to it.state } }

    @Test
    fun withNothingDoneTheFirstLessonIsCurrent() {
        assertEquals(
            listOf("a" to NodeState.CURRENT, "b" to NodeState.OPEN, "c" to NodeState.OPEN, "d" to NodeState.OPEN),
            states(emptySet()),
        )
    }

    @Test
    fun currentMovesToTheFirstLessonThatIsNotDone() {
        assertEquals(
            listOf("a" to NodeState.DONE, "b" to NodeState.DONE, "c" to NodeState.CURRENT, "d" to NodeState.OPEN),
            states(setOf("a", "b")),
        )
    }

    @Test
    fun aLessonDoneOutOfOrderStaysDone() {
        assertEquals(
            listOf("a" to NodeState.CURRENT, "b" to NodeState.OPEN, "c" to NodeState.OPEN, "d" to NodeState.DONE),
            states(setOf("d")),
        )
    }

    @Test
    fun whenEverythingIsDoneThereIsNoCurrentLesson() {
        assertTrue(states(setOf("a", "b", "c", "d")).all { it.second == NodeState.DONE })
    }

    @Test
    fun aUnitIsCompleteWhenAllItsLessonsAreDone() {
        val path = buildPath(curriculum, setOf("a", "b", "c"))

        assertTrue(path[0].complete)
        assertFalse(path[1].complete)
    }

    @Test
    fun theLastOpenLessonOfAUnitCompletesIt() {
        assertTrue(completesUnit(curriculum, completedBefore = setOf("a"), lessonId = "b"))
    }

    @Test
    fun aLessonThatLeavesAnotherOpenDoesNotCompleteTheUnit() {
        assertFalse(completesUnit(curriculum, completedBefore = emptySet(), lessonId = "a"))
    }

    @Test
    fun jumpingAheadStillCompletesTheUnitWhenTheLastLessonIsDoneInAnyOrder() {
        // b first, then a: the second one finishes the unit
        assertFalse(completesUnit(curriculum, completedBefore = emptySet(), lessonId = "b"))
        assertTrue(completesUnit(curriculum, completedBefore = setOf("b"), lessonId = "a"))
    }

    @Test
    fun doingAFinishedUnitAgainIsNotACompletion() {
        assertFalse(completesUnit(curriculum, completedBefore = setOf("a", "b"), lessonId = "b"))
    }

    @Test
    fun aLessonThatIsNotInTheCurriculumCompletesNothing() {
        assertFalse(completesUnit(curriculum, completedBefore = setOf("a", "b"), lessonId = "review"))
    }
}
