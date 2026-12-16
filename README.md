# OpenLingo

<img src="docs/logo.svg" width="96" alt="OpenLingo logo">

OpenLingo is an Android app for learning Czech. Lessons are grouped into units like Duolingo, but each lesson starts with a grammar explanation written by an AI model, and wrong answers are explained by rule.

You bring your own API key. Settings shows where to get one (for Gemini, `https://aistudio.google.com/app/apikey`), with an Open page button and a Paste button. The key is stored encrypted on the device and only sent to the service it belongs to.

The model list is fetched live from the service, so no model names are hard-coded. A sparkle icon on every screen that uses AI opens the model picker, and a choice there applies to the whole app.

## Status

Phase 2. Opening a lesson makes the selected AI model write a grammar explanation and 8 to 10 exercises. The lesson is saved on the phone, so it is only generated once. You then practise typed and multiple choice exercises. Wrong answers are explained, a typed answer in another valid wording can be accepted by the tutor, and an "Ask why" box takes follow-up questions.

A close answer is not a mistake. A missing diacritic, or a small slip the tutor judges harmless, counts as correct and is shown as "Close enough" with the perfect spelling. When you ask why, the tutor is sent your answer and the correct one, so it explains that exact mistake.

Progress is kept on the phone. Every right answer, including a close one, is worth 10 XP. A streak counts the days in a row on which you finished a lesson or a review, and a streak you have not extended yet today is still alive until midnight. A finished lesson keeps its best score, shown under it on the path.

Wrong answers are not lost. They go to the Review tab and come back after 1 day. Each right answer moves a mistake to a longer gap of 2, 4, 8 and 16 days, a wrong answer sends it back to 1 day, and after the last right answer it is done. A review session takes up to 10 mistakes that are due, the longest waiting first.

The home screen is a path of units. Finishing a lesson marks it done, and the path points at the first lesson that is not done. Every lesson stays open, so you can jump ahead.

Going back: during the exercises, the phone's back gesture (or back button) shows the previous exercise with your answer and the feedback you got, read only and without changing the score. Next walks forward again. From the first exercise, back goes to the grammar page, and Back to the exercises there picks up where you left off, with your typed answer kept. The cross still leaves the lesson. A review session has no grammar page, so it only goes back through its own answers.

Word cards: before the exercises, the Review Vocabulary button on the grammar page opens a flip-through of the words the exercises use. The front shows the Czech word with its audio, and tapping turns the card over to the meaning, the gender and plural of a noun, the forms used in this lesson with their case, an example and a note. The AI plans these words first and writes the exercises from them, in the same call as the lesson. The app then checks that every Czech word of every exercise has a card. If words are missing, or the lesson was saved before word cards existed, one short call fills them in while you read the grammar, and a lesson is only checked once. A few tiny words (a, v, na, se, si, je...) get no card.

Voice: the example sentences and correct answers can be played, at normal or slow speed. Lessons include a listen-and-type and a speak-aloud exercise. Speaking uses the phone's speech recognizer (`cs-CZ`) and asks for the microphone permission when first used. The transcript lands in the answer box, so a misheard word can be fixed before checking.

By default lessons are read by the phone's own Czech voice. It is free, works offline and needs a Czech voice installed in the phone's text-to-speech settings. The AI voice is off until you turn on the AI voice switch in Settings.

With the AI voice on, the AI voice model is picked from the live model list, on the Voice tab of the model picker. The same tab lists the voices of the service, each with a button that says a Czech sentence in it, so you can choose the one you like. Each phrase costs one AI call the first time, then the clip is cached on the phone per voice. If the AI voice is not available (no key, no connection, quota used up), the phone's voice is used and a note says why. The speaker buttons on the voice list always use the AI voice, so a voice can be tried with the switch off.

Sound effects: a short sound plays when the feedback appears (one each for right, close enough and wrong) and the right-answer sound rises with right answers in a row. A fanfare plays when a lesson ends, a bigger one when every answer was right and the biggest when the lesson completes a unit. A short sound follows on the first practice of a day, when the streak grows. The sounds are made in code from a list of notes, so there are no audio files. Tapping an answer is silent. Speech stops before a sound plays. They follow the media volume, and the switch is in Settings. See [docs/SOUND_DESIGN.md](docs/SOUND_DESIGN.md).

| Phase | Scope |
|---|---|
| 0 | Scaffold |
| 1 | Gemini lessons: grammar explanation, exercises, answer checking, caching |
| 2 | Voice: Gemini TTS, on-device speech recognition (`cs-CZ`) |
| 3 | XP, streaks, spaced repetition of mistakes |
| 4 | Conversation practice with the Gemini Live API |
| 5 | iOS |

## Layout

- `shared/`: Kotlin Multiplatform module (Android target for now). Models, curriculum loading, the AI provider interface and the Gemini provider, the live model catalog, prompts, lesson parsing, the sound effects, and the voice and storage interfaces.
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

## The curriculum

`androidApp/src/main/assets/curriculum.json` holds 20 units. Units 1 to 10 are A1 and units 11 to 20 are A2. Each unit has 3 to 5 lessons and ends with a review lesson (`"review": true`) that teaches nothing new and mixes the points of the unit. Units 10 and 20 close with a final review of the whole level.

A lesson only needs its metadata. The text and the exercises are written by the AI model when the lesson is opened:

- `grammarFocus`: the points to teach, with examples. The more exact these are, the less the AI drifts.
- `vocabulary` (optional): word groups to use, e.g. "food and drink".
- `review` (optional): marks the review at the end of a unit.

Lesson ids are the cache key of the generated lesson, so never reuse an id for a different lesson. `make test` checks that the file parses, ids are unique, every unit ends with one review, and levels never go backwards.

## Add an AI provider

Implement `AiProvider` (`shared/src/commonMain/kotlin/dev/openlingo/shared/ai/AiProvider.kt`): `validateKey`, `listModels`, `generateJson`, `defaultModel`, plus the `keyHelp` text and link that Settings shows. Then add it to the `AiProviders` list in `AppContainer`. Keys and the chosen model are stored per provider, and Settings shows a provider selector once there is more than one.
