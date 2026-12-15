# Sound design

The app plays a few short sounds so an answer can be felt without reading. This page is the rulebook. A new sound has to follow it.

## Rules

- **Rising means right, falling means not yet.** The wrong sound is two soft falling notes. It has no buzzer.
- **One scale.** Every note is from C major pentatonic (C D E G A), so any two sounds in a row fit together.
- **Short.** An answer sound is at most 0.5 s. A fanfare is at most 1.3 s, and the unit fanfare at most 1.75 s.
- **Quiet.** The peak of any sound stays below 0.8 of full scale, and the voice stays the loudest thing.
- **Never the only signal.** Colors and text still say the same thing. Sound can be turned off in Settings.
- **Silent where nothing was decided.** Tapping an option, typing, menus, loading and errors make no sound.
- **Speech first.** Anything being said or heard stops before a sound plays.

## Sounds

| Sound | When | Notes |
|---|---|---|
| `CORRECT` | green feedback appears | C5 E5 G5, triangle, 70 ms apart |
| `CLOSE` | gold feedback appears | E5 G5, sine, softer |
| `WRONG` | red feedback appears | G4 then E4 sinking to 316 Hz, sine |
| `COMPLETE` | summary of a lesson with a mistake | C5 E5 G5 C6, then a four-note chord |
| `PERFECT` | summary with every answer right | `COMPLETE` plus E6 G6 C7 sparkles |
| `UNIT` | summary of the lesson that completes a unit | C5 G5 C6 E6 G6, then a five-note chord |
| `STREAK` | after the fanfare, on the first practice of a day | a sweep from 400 to 1300 Hz, then G6 and C7 |

### Pitch steps

The `CORRECT` sound rises with the number of perfect answers in a row: 0, +2, +4, +7 and +9 semitones for the 1st to the 5th, and it stays at the top after that. A close or wrong answer starts the count again. This is the one place where sound tells something the screen does not. The pitch is changed with the `SoundPool` playback rate, so no extra sounds are stored.

### Which fanfare

- `UNIT` plays when the lesson just finished was the last open lesson of its unit, whatever the score and in whatever order the lessons were done. Doing a finished unit again does not play it.
- Otherwise `PERFECT` plays if every answer was right, and `COMPLETE` if not. A close answer counts as right for the score but is not a perfect answer.
- `STREAK` plays once, 150 ms after the fanfare ends, if the practice was the first of the day, and only while the summary is still on screen. A review counts as practice.

The notes are data in `SoundDesign`. `SoundSynth` renders them to 16-bit mono PCM at 24 kHz, and the sounds together take about 310 KB. The tests in `SoundSynthTest` keep the rules: start and end silent, peak between 0.2 and 0.8, lengths, pitch direction, range 300 to 2200 Hz.

## How it plays

`SoundCues` maps an outcome and the run of perfect answers to a sound and a pitch step. `LessonViewModel` plays it when the feedback is set, and the fanfare once the result is saved. `SoundEffects` holds the Settings switch and passes the sound to `SoundPoolOutput`. That renders the sounds once at start into WAV files in the cache and plays them with `SoundPool`, on the media volume, without taking audio focus.

## Changing a sound

Change the numbers in `SoundDesign.tones`, run `make test`, then listen on a phone. The cached WAV is rewritten on the next start when its bytes differ.

## Check on a device

- Right, close and wrong are easy to tell apart with the eyes closed.
- A sound is not louder than the voice at the same volume.
- No click at the start or end of a sound.
- Nothing plays with the switch off.
- Music from another app keeps playing and is not paused.
- A sound after a spoken answer does not play over the voice.
