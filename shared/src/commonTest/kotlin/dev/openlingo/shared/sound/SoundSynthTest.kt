package dev.openlingo.shared.sound

import dev.openlingo.shared.voice.AudioClip
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SoundSynthTest {
    private val all = SoundEffect.entries

    private fun samples(clip: AudioClip): List<Double> = List(clip.pcm.size / 2) { i ->
        val raw = (clip.pcm[2 * i].toInt() and 0xFF) or (clip.pcm[2 * i + 1].toInt() shl 8)
        raw / 32768.0
    }

    private fun peak(clip: AudioClip) = samples(clip).maxOf { abs(it) }

    private fun lengthMs(clip: AudioClip) = clip.pcm.size / 2 * 1000.0 / clip.sampleRate

    // counts how often the wave crosses zero in a window, which is twice its pitch for a single note
    private fun pitchAt(clip: AudioClip, fromMs: Int, toMs: Int): Double {
        val s = samples(clip)
        val from = fromMs * clip.sampleRate / 1000
        val to = toMs * clip.sampleRate / 1000
        var crossings = 0
        for (i in from + 1 until to) if ((s[i - 1] < 0) != (s[i] < 0)) crossings++
        return crossings / 2.0 / ((to - from).toDouble() / clip.sampleRate)
    }

    private fun assertNear(expected: Double, actual: Double, tolerance: Double) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected Hz, was $actual Hz")

    @Test
    fun everySoundIsSilentAtTheStartAndTheEnd() {
        for (effect in all) {
            val s = samples(SoundSynth.render(effect))
            assertTrue(abs(s.first()) < 0.002, "$effect starts with a click")
            assertTrue(abs(s.last()) < 0.002, "$effect ends with a click")
        }
    }

    @Test
    fun everySoundIsAudibleButNeverClips() {
        for (effect in all) {
            val p = peak(SoundSynth.render(effect))
            assertTrue(p > 0.2, "$effect is too quiet: $p")
            assertTrue(p < SoundDesign.MAX_PEAK, "$effect is too loud: $p")
        }
    }

    @Test
    fun answerSoundsAreShortAndFanfaresAreLonger() {
        listOf(SoundEffect.CORRECT, SoundEffect.CLOSE, SoundEffect.WRONG).forEach {
            assertTrue(lengthMs(SoundSynth.render(it)) <= 520, "$it is too long")
        }
        listOf(SoundEffect.COMPLETE, SoundEffect.PERFECT).forEach {
            val ms = lengthMs(SoundSynth.render(it))
            assertTrue(ms > 1000 && ms <= 1300, "$it is $ms ms")
        }
    }

    @Test
    fun theUnitFanfareIsTheLongestAndStillUnderTwoSeconds() {
        val unit = lengthMs(SoundSynth.render(SoundEffect.UNIT))
        assertTrue(unit > lengthMs(SoundSynth.render(SoundEffect.PERFECT)) && unit <= 1750, "the unit sound is $unit ms")
    }

    @Test
    fun theStreakSoundSweepsUpAndIsShort() {
        val streak = SoundSynth.render(SoundEffect.STREAK)
        assertTrue(lengthMs(streak) <= 900)
        assertTrue(pitchAt(streak, 200, 260) > pitchAt(streak, 0, 100) + 300, "the sweep rises")
    }

    @Test
    fun theUnitFanfareStartsOnTheSameNoteAsTheLessonFanfare() {
        assertNear(Pitch.C5, pitchAt(SoundSynth.render(SoundEffect.UNIT), 10, 70), 25.0)
    }

    @Test
    fun lengthMsMatchesTheRenderedClip() {
        for (effect in all) {
            val rendered = lengthMs(SoundSynth.render(effect))
            assertTrue(abs(rendered - SoundDesign.lengthMs(effect)) < 1.0, "$effect is $rendered ms")
        }
    }

    @Test
    fun aPerfectLessonRingsLongerThanAFinishedOne() {
        assertTrue(lengthMs(SoundSynth.render(SoundEffect.PERFECT)) > lengthMs(SoundSynth.render(SoundEffect.COMPLETE)))
    }

    @Test
    fun rightAnswersRiseAndTheWrongAnswerFalls() {
        val correct = SoundSynth.render(SoundEffect.CORRECT)
        assertNear(Pitch.C5, pitchAt(correct, 10, 60), 25.0)
        assertNear(Pitch.G5, pitchAt(correct, 300, 390), 25.0)

        val close = SoundSynth.render(SoundEffect.CLOSE)
        assertNear(Pitch.E5, pitchAt(close, 10, 100), 25.0)
        assertNear(Pitch.G5, pitchAt(close, 300, 380), 25.0)

        val wrong = SoundSynth.render(SoundEffect.WRONG)
        assertNear(Pitch.G4, pitchAt(wrong, 10, 100), 20.0)
        assertNear(320.0, pitchAt(wrong, 300, 400), 25.0)
    }

    @Test
    fun everyNoteStaysInTheRangeOfAPhoneSpeaker() {
        for (effect in all) {
            for (tone in SoundDesign.tones(effect)) {
                assertTrue(tone.hz in 300.0..2200.0, "$effect has a note at ${tone.hz} Hz")
            }
        }
    }

    @Test
    fun theSoundsAreDifferentFromEachOther() {
        val clips = all.map { SoundSynth.render(it).pcm }
        for (a in clips.indices) for (b in a + 1 until clips.size) {
            assertFalse(clips[a].contentEquals(clips[b]), "${all[a]} and ${all[b]} sound the same")
        }
    }

    @Test
    fun theSameSoundIsRenderedTheSameEveryTime() {
        for (effect in all) {
            assertContentEquals(SoundSynth.render(effect).pcm, SoundSynth.render(effect).pcm)
        }
    }

    @Test
    fun allTheSoundsTogetherStayUnderAThirdOfAMegabyte() {
        val bytes = all.sumOf { Wav.encode(SoundSynth.render(it)).size }
        assertTrue(bytes < 350_000, "the sounds take $bytes bytes")
    }

    @Test
    fun theSampleRateIsTheOneInTheDesign() {
        assertEquals(SoundDesign.SAMPLE_RATE, SoundSynth.render(SoundEffect.CORRECT).sampleRate)
    }
}
