# OpenLingo

<img src="docs/logo.svg" width="96" alt="OpenLingo logo">

OpenLingo is an Android app for learning Czech. Lessons are grouped into units like Duolingo, but each lesson starts with a grammar explanation written by an AI model, and wrong answers are explained by rule.

You bring your own API key. Settings shows where to get one (for Gemini, `https://aistudio.google.com/app/apikey`), with an Open page button and a Paste button. The key is stored encrypted on the device and only sent to the service it belongs to.

The model list is fetched live from the service, so no model names are hard-coded. The current model is shown as a chip on every screen that uses AI, and tapping it switches the model for the whole app.

## Status

Phase 2. Opening a lesson makes the selected AI model write a grammar explanation and 8 to 10 exercises. The lesson is saved on the phone, so it is only generated once. You then practise typed and multiple choice exercises. Wrong answers are explained, a typed answer in another valid wording can be accepted by the tutor, and an "Ask why" box takes follow-up questions.

A close answer is not a mistake. A missing diacritic, or a small slip the tutor judges harmless, counts as correct and is shown as "Close enough" with the perfect spelling. When you ask why, the tutor is sent your answer and the correct one, so it explains that exact mistake.

The home screen is a path of units. Finishing a lesson marks it done, and the path points at the first lesson that is not done. Every lesson stays open, so you can jump ahead.

Voice: the example sentences and correct answers can be played, at normal or slow speed. Lessons include a listen-and-type and a speak-aloud exercise. Speaking uses the phone's speech recognizer (`cs-CZ`) and asks for the microphone permission when first used. The transcript lands in the answer box, so a misheard word can be fixed before checking.

The AI voice model is picked from the live model list, on the Voice tab of the model picker. The same tab lists the voices of the service, each with a button that says a Czech sentence in it, so you can choose the one you like. Clips are saved per voice. Clips are cached on the phone. If the AI voice is not available (no key, no connection, quota used up), the phone's own Czech voice is used, which needs a Czech voice installed in the phone's text-to-speech settings.

| Phase | Scope |
|---|---|
| 0 | Scaffold |
| 1 | Gemini lessons: grammar explanation, exercises, answer checking, caching |
| 2 | Voice: Gemini TTS, on-device speech recognition (`cs-CZ`) |
| 3 | XP, streaks, spaced repetition of mistakes |
| 4 | Conversation practice with the Gemini Live API |
| 5 | iOS |

## Layout

- `shared/`: Kotlin Multiplatform module (Android target for now). Models, curriculum loading, the AI provider interface and the Gemini provider, the live model catalog, prompts, lesson parsing, and the voice and storage interfaces.
- `androidApp/`: Compose UI, storage implementations and `assets/curriculum.json`.

## Build and run

You need JDK 17 and the Android SDK (`ANDROID_HOME` set). Then run:

```shell
make test
make build
make run
```

`make run` installs the app on a connected device or emulator and starts it.

To look at the screens without a phone, run `make screenshots`. It renders them to `androidApp/src/test/snapshots/images`. It needs a JVM that can attach to itself, so it can fail inside a sandbox. The renderer ignores variable font weights, so text looks lighter there than on a phone.

## Fonts

The app bundles Fredoka and Nunito, both under the SIL Open Font License. The license texts are in `docs/licenses`.

## Releases

Use [Conventional Commits](https://www.conventionalcommits.org/). release-please keeps a Release PR open on `main`. Merging it tags the release and attaches the APK. See [`docs/RELEASE_PIPELINE.md`](docs/RELEASE_PIPELINE.md).

## Add a lesson

Add an entry to `androidApp/src/main/assets/curriculum.json` under a unit. `grammarFocus` is passed to the AI when the lesson content is generated, so write it as the grammar points you want explained. `make test` checks that the file parses and that lesson ids are unique.

## Add an AI provider

Implement `AiProvider` (`shared/src/commonMain/kotlin/dev/openlingo/shared/ai/AiProvider.kt`): `validateKey`, `listModels`, `generateJson`, `defaultModel`, plus the `keyHelp` text and link that Settings shows. Then add it to the `AiProviders` list in `AppContainer`. Keys and the chosen model are stored per provider, and Settings shows a provider selector once there is more than one.
