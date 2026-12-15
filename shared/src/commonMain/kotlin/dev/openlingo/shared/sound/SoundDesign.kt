package dev.openlingo.shared.sound

/** SoundEffect is every sound the app plays on its own. Speech is not one of them. */
enum class SoundEffect {
    /** CORRECT plays when the green feedback panel appears. */
    CORRECT,

    /** CLOSE plays when the gold panel appears: the answer is right in substance but not perfect. */
    CLOSE,

    /** WRONG plays when the red panel appears. */
    WRONG,

    /** COMPLETE plays when the summary of a finished lesson appears. */
    COMPLETE,

    /** PERFECT plays instead of [COMPLETE] when every answer was right. */
    PERFECT,

    /** UNIT plays instead of [COMPLETE] or [PERFECT] when the lesson finished the last open lesson of a unit. */
    UNIT,

    /** STREAK plays after the fanfare, on the first practice of a day. */
    STREAK,
}

enum class Shape { SINE, TRIANGLE }

/**
 * Tone is one note of a sound. It starts [startMs] after the sound starts, is held for [holdMs] and then fades out
 * over [releaseMs]. [level] is the loudness of this note alone, 0 to 1. If [glideToHz] is set the pitch slides to it.
 */
data class Tone(
    val startMs: Int,
    val hz: Double,
    val holdMs: Int,
    val level: Double,
    val shape: Shape,
    val releaseMs: Int = DEFAULT_RELEASE_MS,
    val glideToHz: Double? = null,
) {
    val endMs: Int get() = startMs + holdMs + releaseMs
}

const val DEFAULT_RELEASE_MS = 140

/**
 * Pitches in Hz, equal temperament with A4 = 440. Only the notes of the C major pentatonic scale (C D E G A) are
 * used, so two sounds that follow each other never clash.
 */
object Pitch {
    const val E4 = 329.63
    const val G4 = 392.0
    const val C5 = 523.25
    const val E5 = 659.25
    const val G5 = 783.99
    const val C6 = 1046.5
    const val E6 = 1318.51
    const val G6 = 1567.98
    const val C7 = 2093.0
}

/**
 * SoundDesign holds the notes of each sound as data. Rising pitch means right and falling means not yet.
 * Levels leave headroom, so a sound never clips and stays below the voice. The tests keep these rules.
 */
object SoundDesign {
    /** SAMPLE_RATE is low on purpose: the highest note is 2 kHz, and the clips stay small. */
    const val SAMPLE_RATE = 24_000

    /** MAX_PEAK is the loudest a sound may get, as a share of full scale. */
    const val MAX_PEAK = 0.8

    /** lengthMs is how long a sound lasts, fade-out included. */
    fun lengthMs(effect: SoundEffect): Int = tones(effect).maxOf { it.endMs }

    fun tones(effect: SoundEffect): List<Tone> = when (effect) {
        // C5 E5 G5, a rising major arpeggio
        SoundEffect.CORRECT -> listOf(
            Tone(0, Pitch.C5, 110, 0.34, Shape.TRIANGLE, releaseMs = 100),
            Tone(70, Pitch.E5, 110, 0.34, Shape.TRIANGLE, releaseMs = 100),
            Tone(140, Pitch.G5, 260, 0.34, Shape.TRIANGLE, releaseMs = 100),
        )
        // E5 G5, shorter and softer: the answer is accepted without a flourish
        SoundEffect.CLOSE -> listOf(
            Tone(0, Pitch.E5, 160, 0.36, Shape.SINE, releaseMs = 100),
            Tone(110, Pitch.G5, 280, 0.30, Shape.SINE, releaseMs = 100),
        )
        // G4 E4 sinking a little: gentle, with no buzzer
        SoundEffect.WRONG -> listOf(
            Tone(0, Pitch.G4, 140, 0.30, Shape.SINE, releaseMs = 100),
            Tone(110, Pitch.E4, 280, 0.26, Shape.SINE, releaseMs = 100, glideToHz = 316.0),
        )
        SoundEffect.COMPLETE -> fanfare()
        // the same fanfare with three sparkles on top
        SoundEffect.PERFECT -> fanfare() + listOf(
            Tone(620, Pitch.E6, 90, 0.15, Shape.SINE, releaseMs = 300),
            Tone(700, Pitch.G6, 90, 0.13, Shape.SINE, releaseMs = 300),
            Tone(790, Pitch.C7, 120, 0.11, Shape.SINE, releaseMs = 350),
        )
        // a longer rise to the top of the scale, then a wide five-note chord
        SoundEffect.UNIT -> listOf(
            Tone(0, Pitch.C5, 150, 0.28, Shape.TRIANGLE),
            Tone(80, Pitch.G5, 150, 0.28, Shape.TRIANGLE),
            Tone(160, Pitch.C6, 150, 0.28, Shape.TRIANGLE),
            Tone(240, Pitch.E6, 150, 0.28, Shape.TRIANGLE),
            Tone(320, Pitch.G6, 200, 0.26, Shape.TRIANGLE),
        ) + listOf(Pitch.C5, Pitch.E5, Pitch.G5, Pitch.C6, Pitch.E6).map {
            Tone(440, it, 800, 0.08, Shape.SINE, releaseMs = 450)
        }
        // a sweep up, then two bright notes, like a flame catching
        SoundEffect.STREAK -> listOf(
            Tone(0, 400.0, 260, 0.22, Shape.SINE, releaseMs = 60, glideToHz = 1300.0),
            Tone(300, Pitch.G6, 80, 0.20, Shape.SINE, releaseMs = 300),
            Tone(380, Pitch.C7, 140, 0.17, Shape.SINE, releaseMs = 300),
        )
    }

    // C5 E5 G5 C6, then all four at once as a soft chord
    private fun fanfare(): List<Tone> = listOf(
        Tone(0, Pitch.C5, 150, 0.30, Shape.TRIANGLE),
        Tone(90, Pitch.E5, 150, 0.30, Shape.TRIANGLE),
        Tone(180, Pitch.G5, 150, 0.30, Shape.TRIANGLE),
        Tone(270, Pitch.C6, 200, 0.30, Shape.TRIANGLE),
    ) + listOf(Pitch.C5, Pitch.E5, Pitch.G5, Pitch.C6).map {
        Tone(380, it, 500, 0.10, Shape.SINE, releaseMs = 350)
    }
}
