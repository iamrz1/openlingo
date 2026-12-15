package dev.openlingo.shared.sound

import dev.openlingo.shared.lesson.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SoundCuesTest {
    @Test
    fun eachOutcomeHasItsOwnSound() {
        assertEquals(SoundEffect.CORRECT, SoundCues.forAnswer(Outcome.CORRECT).effect)
        assertEquals(SoundEffect.CLOSE, SoundCues.forAnswer(Outcome.CLOSE).effect)
        assertEquals(SoundEffect.WRONG, SoundCues.forAnswer(Outcome.WRONG).effect)
    }

    @Test
    fun everyOutcomeIsCovered() {
        assertEquals(Outcome.entries.size, Outcome.entries.map { SoundCues.forAnswer(it).effect }.toSet().size)
    }

    @Test
    fun rightAnswersInARowClimbTheScaleAndStayAtTheTop() {
        val steps = (1..8).map { SoundCues.forAnswer(Outcome.CORRECT, run = it).semitones }

        assertEquals(listOf(0, 2, 4, 7, 9, 9, 9, 9), steps)
    }

    @Test
    fun theStepsArePentatonicAndAlwaysGoUp() {
        // 0 2 4 7 9 are C D E G A, so the raised sound is still in the scale
        assertEquals(listOf(0, 2, 4, 7, 9), SoundCues.PITCH_STEPS)
        assertTrue(SoundCues.PITCH_STEPS.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun onlyAPerfectAnswerIsRaised() {
        assertEquals(0, SoundCues.forAnswer(Outcome.CLOSE, run = 5).semitones)
        assertEquals(0, SoundCues.forAnswer(Outcome.WRONG, run = 5).semitones)
    }

    @Test
    fun aRunBelowOneIsTreatedAsTheFirstAnswer() {
        assertEquals(0, SoundCues.forAnswer(Outcome.CORRECT, run = 0).semitones)
    }

    @Test
    fun playbackRateFollowsTheSemitones() {
        assertEquals(1f, SoundCue(SoundEffect.CORRECT, 0).rate)
        assertEquals(2f, SoundCue(SoundEffect.CORRECT, 12).rate, 0.0001f)
        assertEquals(1.4983f, SoundCue(SoundEffect.CORRECT, 7).rate, 0.001f)
        assertTrue(SoundCue(SoundEffect.CORRECT, SoundCues.PITCH_STEPS.last()).rate < 2f, "SoundPool stops at 2")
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

    @Test
    fun aFinishedUnitWinsOverEveryOtherFanfare() {
        assertEquals(SoundEffect.UNIT, SoundCues.forSummary(correct = 10, total = 10, unitFinished = true))
        assertEquals(SoundEffect.UNIT, SoundCues.forSummary(correct = 3, total = 10, unitFinished = true))
    }
}
