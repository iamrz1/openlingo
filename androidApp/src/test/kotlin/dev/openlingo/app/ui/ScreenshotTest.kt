package dev.openlingo.app.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.openlingo.app.ui.theme.OL
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import dev.openlingo.app.ui.components.AppTabs
import dev.openlingo.app.ui.components.Tab
import dev.openlingo.app.ui.home.HomeContent
import dev.openlingo.app.ui.review.ReviewContent
import dev.openlingo.app.ui.review.ReviewUiState
import dev.openlingo.shared.progress.SessionReward
import dev.openlingo.app.ui.home.HomeUiState
import dev.openlingo.app.ui.lesson.LessonActions
import dev.openlingo.app.ui.lesson.LessonContent
import dev.openlingo.app.ui.lesson.LessonUiState
import dev.openlingo.app.ui.lesson.Stage
import dev.openlingo.app.ui.settings.KeyStatus
import dev.openlingo.app.ui.settings.ProviderOption
import dev.openlingo.app.ui.settings.SettingsContent
import dev.openlingo.app.ui.settings.SettingsUiState
import dev.openlingo.app.VoicePreview
import dev.openlingo.shared.ai.AiModel
import dev.openlingo.shared.ai.GEMINI_VOICES
import dev.openlingo.shared.ai.ModelKind
import dev.openlingo.shared.ai.KeyHelp
import dev.openlingo.shared.ai.ModelCatalogState
import dev.openlingo.shared.domain.CourseUnit
import dev.openlingo.shared.domain.Curriculum
import dev.openlingo.shared.domain.Example
import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.LessonRef
import dev.openlingo.shared.domain.WordCard
import dev.openlingo.app.ui.lesson.WordsStep
import dev.openlingo.shared.lesson.AnswerHistory
import dev.openlingo.shared.lesson.AnsweredExercise
import dev.openlingo.shared.lesson.Feedback
import dev.openlingo.shared.lesson.Outcome
import dev.openlingo.shared.progress.buildPath
import org.junit.Rule
import org.junit.Test

/**
 * ScreenshotTest renders the screens with fixed states, to look at them without a phone.
 * Run it with `make screenshots`, then open the images in `androidApp/src/test/snapshots/images`.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.Light.NoActionBar")

    private object NoActions : LessonActions {
        override fun load(forceRefresh: Boolean) = Unit
        override fun startPractice() = Unit
        override fun openWords() = Unit
        override fun closeWords() = Unit
        override fun onInputChange(value: String) = Unit
        override fun check() = Unit
        override fun next() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun retryLesson() = Unit
        override fun onQuestionChange(value: String) = Unit
        override fun askWhy() = Unit
        override fun play(text: String, slow: Boolean) = Unit
        override fun listen() = Unit
        override fun micDenied() = Unit
        override fun stopVoice() = Unit
    }

    private val modelState = ModelCatalogState(
        providerId = "gemini",
        providerName = "Google Gemini",
        supportsSpeech = true,
        models = listOf(
            AiModel("gemini-flash-lite-latest", "Flash Lite"),
            AiModel("gemini-flash-latest", "Flash"),
        ),
        speechModels = listOf(AiModel("example-flash-tts", "Flash TTS", ModelKind.SPEECH)),
        selectedId = "gemini-flash-lite-latest",
        selectedSpeechId = "example-flash-tts",
        voices = GEMINI_VOICES,
        selectedVoice = "Kore",
    )

    // the microphone permission launcher asks for an activity, and a screenshot has none
    private val noActivity = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) = Unit
        }
    }

    private fun show(content: @Composable () -> Unit) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides noActivity) { OpenLingoTheme { content() } }
        }
    }

    @Composable
    private fun Chip() = ModelPickerButton(modelState, VoicePreview(), ModelPickerActions.None)

    private val ref = LessonRef("u3-ordering", "Ordering food", "A1", listOf("accusative singular of feminine nouns (-a to -u)"))

    private val choice = Exercise(
        ExerciseType.MULTIPLE_CHOICE, "Dám si jednu ___.", listOf("káva", "kávu", "kávy", "kávě"), "kávu",
        "Dát si takes the accusative. Feminine nouns ending in -a change to -u: káva, kávu.",
    )
    private val translate = Exercise(
        ExerciseType.TRANSLATE_TO_CZECH, "I will have a coffee.", answer = "Dám si kávu.",
        explanation = "Dát si takes the accusative, so káva becomes kávu.",
    )
    private val speak = Exercise(ExerciseType.SPEAK, "Say in Czech: I am at home.", answer = "Jsem doma.")

    private val lesson = Lesson(
        "u3-ordering",
        "Ordering food",
        "After dát si (to have, to order) and chtít (to want), the thing you get goes into the accusative. " +
            "Feminine nouns that end in -a change it to -u: káva becomes kávu and polévka becomes polévku. " +
            "Neuter nouns and masculine nouns for things do not change: čaj stays čaj and pivo stays pivo.",
        listOf(choice, translate, speak),
        listOf(
            Example("Dám si kávu.", "I will have a coffee."),
            Example("Chci polévku.", "I want a soup."),
            Example("Máte čaj?", "Do you have tea?"),
        ),
        words = listOf(
            WordCard(
                "káva", "coffee", pos = "noun", gender = "f.", plural = "kávy",
                forms = listOf("kávu (accusative)"),
                example = Example("Dám si kávu.", "I will have a coffee."),
                note = "Nouns in -a change to -u in the accusative.",
            ),
            WordCard("dát si", "to have, to order", pos = "verb", forms = listOf("dám si (I will have)"), example = Example("Dám si polévku.", "I will have a soup.")),
            WordCard("polévka", "soup", pos = "noun", gender = "f.", plural = "polévky", forms = listOf("polévku (accusative)")),
            WordCard("chtít", "to want", pos = "verb", forms = listOf("chci (I want)"), note = "Irregular: chci, chceš, chce, chceme, chcete, chtějí."),
        ),
        wordsChecked = true,
    )

    private fun lessonState(stage: Stage, exercise: Exercise? = null, block: LessonUiState.() -> LessonUiState = { this }) =
        LessonUiState(stage = stage, ref = ref, lesson = lesson, exercise = exercise, index = 3, total = 9).block()

    private fun lessonScreen(state: LessonUiState) {
        show { LessonContent(state, NoActions, modelChip = { Chip() }, onOpenSettings = {}, onBack = {}) }
    }

    @Test
    fun home() {
        val curriculum = Curriculum(
            listOf(
                CourseUnit("u1", "Základy", "Greetings, introductions and the verb být (to be).", listOf(
                    LessonRef("u1-greetings", "Greetings and politeness", grammarFocus = listOf("formal vs informal address")),
                    LessonRef("u1-byt", "The verb být", grammarFocus = listOf("present tense of být")),
                )),
                CourseUnit("u2", "Lidé a věci", "People and things: gender, pronouns and simple plurals.", listOf(
                    LessonRef("u2-gender", "Gender of nouns", grammarFocus = listOf("masculine, feminine and neuter")),
                    LessonRef("u2-pronouns", "Personal pronouns", grammarFocus = listOf("já, ty, on, ona, ono")),
                )),
                CourseUnit("u3", "Jídlo", "Food and drink, ordering, and your first look at the accusative case.", listOf(
                    LessonRef("u3-ordering", "Ordering food", grammarFocus = listOf("accusative of feminine nouns (-a to -u)")),
                    LessonRef("u3-numbers", "Numbers 1 to 10", grammarFocus = listOf("ř, č and š")),
                )),
            ),
        )
        val path = buildPath(curriculum, setOf("u1-greetings", "u1-byt", "u2-gender", "u2-pronouns"))
        val state = HomeUiState(path = path, xp = 320, streak = 4, scores = mapOf("u1-greetings" to 90, "u1-byt" to 78, "u2-gender" to 100, "u2-pronouns" to 85))
        show {
            Column {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { HomeContent(state, onOpenLesson = {}, onOpenSettings = {}) }
                AppTabs(Tab.Learn, dueReviews = 3, onSelect = {})
            }
        }
    }

    @Test
    fun grammarFirst() = lessonScreen(lessonState(Stage.Explain))

    @Test
    fun exerciseChoice() = lessonScreen(lessonState(Stage.Practice, choice) { copy(input = "káva") })

    @Test
    fun feedbackWrong() = lessonScreen(
        lessonState(Stage.Practice, choice) {
            copy(input = "káva", feedback = Feedback(Outcome.WRONG, choice.explanation, choice.answer))
        },
    )

    @Test
    fun feedbackCloseEnough() = lessonScreen(
        lessonState(Stage.Practice, translate) {
            copy(
                input = "dam si kavu",
                feedback = Feedback(
                    Outcome.CLOSE,
                    "Well done. For a perfect answer write Dám si kávu, because diacritics can change a Czech word.",
                    translate.answer,
                ),
            )
        },
    )

    @Test
    fun feedbackCorrect() = lessonScreen(
        lessonState(Stage.Practice, translate) {
            copy(input = "Dám si kávu.", feedback = Feedback(Outcome.CORRECT, translate.explanation, translate.answer))
        },
    )

    @Test
    fun lookingBackAtAnAnswer() = lessonScreen(
        lessonState(Stage.Practice, translate) {
            copy(
                history = AnswerHistory(
                    answered = listOf(
                        AnsweredExercise(choice, "káva", Feedback(Outcome.WRONG, choice.explanation, choice.answer)),
                        AnsweredExercise(translate, "Dám si kávu.", Feedback(Outcome.CORRECT, translate.explanation, translate.answer)),
                    ),
                    viewing = 0,
                ),
            )
        },
    )

    @Test
    fun firstExerciseHasAWayBackToTheGrammar() = lessonScreen(lessonState(Stage.Practice, choice) { copy(index = 0, input = "káva") })

    @Test
    fun speakListening() = lessonScreen(lessonState(Stage.Practice, speak) { copy(listening = true, input = "jsem doma") })

    @Test
    fun summary() = lessonScreen(
        lessonState(Stage.Done) { copy(correct = 7, total = 9, mistakes = listOf(choice, translate), reward = SessionReward(xp = 70, streak = 4)) },
    )

    @Test
    fun reviewDone() = lessonScreen(
        lessonState(Stage.Done) { copy(isReview = true, correct = 4, total = 5, reward = SessionReward(xp = 40, streak = 1)) },
    )

    @Test
    fun reviewWithMistakesDue() {
        show {
            Column {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { ReviewContent(ReviewUiState(due = 7, waiting = 4), onPractise = {}) }
                AppTabs(Tab.Review, dueReviews = 7, onSelect = {})
            }
        }
    }

    @Test
    fun reviewEmpty() {
        show {
            Column {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { ReviewContent(ReviewUiState(due = 0, waiting = 0), onPractise = {}) }
                AppTabs(Tab.Review, dueReviews = 0, onSelect = {})
            }
        }
    }

    @Test
    fun failed() = lessonScreen(
        LessonUiState(
            stage = Stage.Failed,
            ref = ref,
            error = "Gemini is having problems. Try again in a moment or switch model. (HTTP 503: The model is overloaded.)",
        ),
    )

    @Test
    fun settingsWithoutKey() {
        val state = SettingsUiState(
            providers = listOf(ProviderOption("gemini", "Google Gemini")),
            providerId = "gemini",
            providerName = "Google Gemini",
            keyHelp = KeyHelp(
                "https://aistudio.google.com/app/apikey",
                listOf(
                    "Open Google AI Studio and sign in with your Google account.",
                    "Choose Create API key. Pick a project or let it create one.",
                    "Copy the key.",
                    "Come back here and paste it below.",
                ),
            ),
            status = KeyStatus.Idle,
        )
        show { SettingsContent(state, modelChip = { Chip() }, onKeyChange = {}, onSaveKey = {}, onRemoveKey = {}, onSelectProvider = {}, onSoundEffects = {}, onAiVoice = {}) }
    }

    @Test
    fun voicePicker() {
        show {
            Column(Modifier.background(OL.colors.card)) {
                ModelPickerContent(
                    state = modelState,
                    preview = VoicePreview(playing = "Puck"),
                    actions = ModelPickerActions.None,
                    kind = ModelKind.SPEECH,
                    onKind = {},
                    onPicked = {},
                )
            }
        }
    }

    @Test
    fun homeWithTheRealFirstUnit() {
        val real = dev.openlingo.shared.curriculum.parseCurriculum(java.io.File("src/main/assets/curriculum.json").readText())
        val firstUnit = Curriculum(listOf(real.units.first()))
        val path = buildPath(firstUnit, setOf("u1-greetings"))
        show { HomeContent(HomeUiState(path = path), onOpenLesson = {}, onOpenSettings = {}) }
    }

    @Test
    fun grammarWhileTheWordsAreBeingPrepared() = lessonScreen(
        LessonUiState(
            stage = Stage.Explain,
            ref = ref,
            lesson = lesson.copy(words = emptyList(), wordsChecked = false),
            total = 9,
            wordsLoading = true,
        ),
    )

    private fun wordsScreen(page: Int, flipped: Boolean) {
        val state = lessonState(Stage.Words)
        show { WordsStep(state, NoActions, modelChip = { Chip() }, startPage = page, startFlipped = flipped) }
    }

    @Test
    fun wordCardFront() = wordsScreen(page = 0, flipped = false)

    @Test
    fun wordCardBack() = wordsScreen(page = 0, flipped = true)

    @Test
    fun lastWordCard() = wordsScreen(page = 3, flipped = true)
}
