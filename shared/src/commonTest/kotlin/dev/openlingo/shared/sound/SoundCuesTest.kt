package dev.openlingo.shared.sound

import dev.openlingo.shared.lesson.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals

class SoundCuesTest {
    @Test
    fun eachOutcomeHasItsOwnSound() {
        assertEquals(SoundEffect.CORRECT, SoundCues.forAnswer(Outcome.CORRECT))
        assertEquals(SoundEffect.CLOSE, SoundCues.forAnswer(Outcome.CLOSE))
        assertEquals(SoundEffect.WRONG, SoundCues.forAnswer(Outcome.WRONG))
    }

    @Test
    fun everyOutcomeIsCovered() {
        assertEquals(Outcome.entries.size, Outcome.entries.map { SoundCues.forAnswer(it) }.toSet().size)
    }

    @Test
    fun aSessionWithEveryAnswerRightGetsTheBigFanfare() {
        assertEquals(SoundEffect.PERFECT, SoundCues.forSummary(correct = 10, total = 10))
    }

    @Test
    fun aSessionWithAMistakeGetsTheNormalFanfare() {
        assertEquals(SoundEffect.COMPLETE, SoundCues.forSummary(correct = 9, total = 10))
        assertEquals(SoundEffect.COMPLETE, SoundCues.forSummary(correct = 0, total = 10))
    }

    @Test
    fun anEmptySessionIsNotPerfect() {
        assertEquals(SoundEffect.COMPLETE, SoundCues.forSummary(correct = 0, total = 0))
    }
}
