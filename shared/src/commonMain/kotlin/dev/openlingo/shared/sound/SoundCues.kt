package dev.openlingo.shared.sound

import dev.openlingo.shared.lesson.Outcome

/** SoundCues decides which sound goes with an event. It has no state, so the whole mapping can be tested. */
object SoundCues {
    /** forAnswer is the sound for the feedback of one exercise. */
    fun forAnswer(outcome: Outcome): SoundEffect = when (outcome) {
        Outcome.CORRECT -> SoundEffect.CORRECT
        Outcome.CLOSE -> SoundEffect.CLOSE
        Outcome.WRONG -> SoundEffect.WRONG
    }

    /** forSummary is the sound for the end of a session: a bigger one when every answer was right. */
    fun forSummary(correct: Int, total: Int): SoundEffect =
        if (total > 0 && correct == total) SoundEffect.PERFECT else SoundEffect.COMPLETE
}
