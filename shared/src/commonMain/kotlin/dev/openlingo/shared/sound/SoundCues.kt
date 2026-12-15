package dev.openlingo.shared.sound

import dev.openlingo.shared.lesson.Outcome
import kotlin.math.pow

/** SoundCue is a sound with the number of semitones it is raised by. 0 is the pitch it was written in. */
data class SoundCue(val effect: SoundEffect, val semitones: Int = 0) {
    /** rate is the playback speed that raises the pitch by [semitones]. */
    val rate: Float get() = 2.0.pow(semitones / 12.0).toFloat()
}

/** SoundCues decides which sound goes with an event. It has no state, so the whole mapping can be tested. */
object SoundCues {
    /**
     * PITCH_STEPS are the semitones of the 1st, 2nd, 3rd... right answer in a row. They are the notes of the
     * pentatonic scale again (C D E G A), so a long run goes up and stays at the top.
     */
    val PITCH_STEPS = listOf(0, 2, 4, 7, 9)

    /**
     * forAnswer is the sound for the feedback of one exercise. [run] is the number of perfect answers in a row,
     * this one included. Only a perfect answer is raised, so the pitch tells how well the run is going.
     */
    fun forAnswer(outcome: Outcome, run: Int = 1): SoundCue = when (outcome) {
        Outcome.CORRECT -> SoundCue(SoundEffect.CORRECT, PITCH_STEPS[(run - 1).coerceIn(0, PITCH_STEPS.lastIndex)])
        Outcome.CLOSE -> SoundCue(SoundEffect.CLOSE)
        Outcome.WRONG -> SoundCue(SoundEffect.WRONG)
    }

    /**
     * forSummary is the sound for the end of a session. A unit that was just finished wins over everything else,
     * and every answer right is bigger than a plain finish.
     */
    fun forSummary(correct: Int, total: Int, unitFinished: Boolean = false): SoundEffect = when {
        unitFinished -> SoundEffect.UNIT
        total > 0 && correct == total -> SoundEffect.PERFECT
        else -> SoundEffect.COMPLETE
    }
}
