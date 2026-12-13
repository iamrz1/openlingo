# OpenLingo

OpenLingo is an Android app for learning Czech. Lessons are grouped into units like Duolingo, but each lesson starts with a grammar explanation written by Gemini, and wrong answers are explained by rule.

You bring your own Gemini API key from `https://aistudio.google.com/app/apikey`. It is stored encrypted on the device and only sent to Google.

## Status

Phase 1. Opening a lesson makes Gemini write a grammar explanation and 8 to 10 exercises. The lesson is saved on the phone, so it is only generated once. You then practise typed and multiple choice exercises. Wrong answers are explained, a typed answer in another valid wording can be accepted by the tutor, and an "Ask why" box takes follow-up questions. Voice is not wired up yet.

| Phase | Scope |
|---|---|
| 0 | Scaffold |
| 1 | Gemini lessons: grammar explanation, exercises, answer checking, caching |
| 2 | Voice: Gemini TTS, on-device speech recognition (`cs-CZ`) |
| 3 | XP, streaks, spaced repetition of mistakes |
| 4 | Conversation practice with the Gemini Live API |
| 5 | iOS |

## Layout

- `shared/`: Kotlin Multiplatform module (Android target for now). Models, curriculum loading, the Gemini client, prompts, lesson parsing, and the voice and storage interfaces.
- `androidApp/`: Compose UI, storage implementations and `assets/curriculum.json`.

## Build and run

You need JDK 17 and the Android SDK (`ANDROID_HOME` set). Then run:

```shell
make test
make build
make run
```

`make run` installs the app on a connected device or emulator and starts it.

## Releases

Use [Conventional Commits](https://www.conventionalcommits.org/). release-please keeps a Release PR open on `main`. Merging it tags the release and attaches the APK. See [`docs/RELEASE_PIPELINE.md`](docs/RELEASE_PIPELINE.md).

## Add a lesson

Add an entry to `androidApp/src/main/assets/curriculum.json` under a unit. `grammarFocus` is passed to Gemini when the lesson content is generated, so write it as the grammar points you want explained. `make test` checks that the file parses and that lesson ids are unique.
