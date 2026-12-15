# Sound design

The app plays a few short sounds so an answer can be felt without reading. This page is the rulebook. A new sound has to follow it.

## Rules

- **Rising means right, falling means not yet.** The wrong sound is two soft falling notes. It has no buzzer.
- **One scale.** Every note is from C major pentatonic (C D E G A), so any two sounds in a row fit together.
- **Short.** An answer sound is at most 0.5 s. A fanfare is at most 1.3 s.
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

The notes are data in `SoundDesign`. `SoundSynth` renders them to 16-bit mono PCM at 24 kHz, and the sounds together take about 190 KB. The tests in `SoundSynthTest` keep the rules: start and end silent, peak between 0.2 and 0.8, lengths, pitch direction, range 300 to 2200 Hz.

## How it plays

`SoundCues` maps an outcome to a sound. `LessonViewModel` plays it when the feedback is set, and the fanfare when the last exercise is done. `SoundEffects` holds the Settings switch and passes the sound to `SoundPoolOutput`. That renders the sounds once at start into WAV files in the cache and plays them with `SoundPool`, on the media volume, without taking audio focus.

## Changing a sound

Change the numbers in `SoundDesign.tones`, run `make test`, then listen on a phone. The cached WAV is rewritten on the next start when its bytes differ.

## Check on a device

- Right, close and wrong are easy to tell apart with the eyes closed.
- A sound is not louder than the voice at the same volume.
- No click at the start or end of a sound.
- Nothing plays with the switch off.
- Music from another app keeps playing and is not paused.
- A sound after a spoken answer does not play over the voice.
