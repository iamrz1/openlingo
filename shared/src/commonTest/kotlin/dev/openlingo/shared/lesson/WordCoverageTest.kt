package dev.openlingo.shared.lesson

import dev.openlingo.shared.domain.Exercise
import dev.openlingo.shared.domain.ExerciseType
import dev.openlingo.shared.domain.Lesson
import dev.openlingo.shared.domain.WordCard
import kotlin.test.Test
import kotlin.test.assertEquals

class WordCoverageTest {
    private fun lesson(exercises: List<Exercise>, words: List<WordCard>) = Lesson("l", "t", "e", exercises, words = words)

    private val kava = WordCard("káva", "coffee", pos = "noun", gender = "f.", plural = "kávy", forms = listOf("kávu (accusative)"))
    private val dat = WordCard("dát si", "to have, to order", pos = "verb", forms = listOf("dám si (I will have)"))

    @Test
    fun aWordIsCoveredByItsDictionaryFormItsPluralAndItsListedForms() {
        val exercises = listOf(
            Exercise(ExerciseType.TRANSLATE_TO_CZECH, "A coffee, please.", answer = "Kávu, prosím."),
            Exercise(ExerciseType.TRANSLATE_TO_CZECH, "Two coffees.", answer = "Dvě kávy."),
            Exercise(ExerciseType.TRANSLATE_TO_CZECH, "Coffee is hot.", answer = "Káva je horká."),
        )

        val missing = WordCoverage.missing(lesson(exercises, listOf(kava)))

        assertEquals(listOf("prosím", "dvě", "horká"), missing)
    }

    @Test
    fun caseAndDiacriticsDoNotMatterForCoverage() {
        val exercise = Exercise(ExerciseType.LISTEN_AND_TYPE, "Listen and type what you hear.", answer = "KAVU")

        assertEquals(emptyList(), WordCoverage.missing(lesson(listOf(exercise), listOf(kava))))
    }

    @Test
    fun tinyWordsNeedNoCard() {
        val exercise = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "I am at home and I have it.", answer = "Jsem v kavárně a mám to.")

        assertEquals(listOf("kavárně", "mám"), WordCoverage.missing(lesson(listOf(exercise), emptyList())))
    }

    @Test
    fun englishHintsInBracketsAreNotCzechWords() {
        val exercise = Exercise(
            ExerciseType.MULTIPLE_CHOICE, "Ona ___ doma. (She is at home.)", listOf("je", "jsem"), "je",
        )

        assertEquals(listOf("ona", "doma"), WordCoverage.missing(lesson(listOf(exercise), emptyList())), "she, is and at home in the bracket are not checked, and je and jsem are tiny words")
    }

    @Test
    fun onlyTheCzechSideOfAnExerciseIsChecked() {
        val toCzech = Exercise(ExerciseType.TRANSLATE_TO_CZECH, "I will have a coffee.", answer = "Dám si kávu.")
        val toEnglish = Exercise(ExerciseType.TRANSLATE_TO_ENGLISH, "Dám si kávu.", answer = "I will have a coffee.")
        val speak = Exercise(ExerciseType.SPEAK, "Say in Czech: a coffee", answer = "Kávu.")
        val listen = Exercise(ExerciseType.LISTEN_AND_TYPE, "Listen and type what you hear.", answer = "Dám si kávu.")

        // none of the English words (will, have, coffee, say, listen, type) appear
        assertEquals(emptyList(), WordCoverage.missing(lesson(listOf(toCzech, toEnglish, speak, listen), listOf(kava, dat))))
    }

    @Test
    fun aFillEndingExerciseChecksItsSentenceAndItsAnswer() {
        val exercise = Exercise(ExerciseType.FILL_ENDING, "Dám si jednu kávu___", answer = "u")

        assertEquals(listOf("jednu"), WordCoverage.missing(lesson(listOf(exercise), listOf(kava, dat))))
    }

    @Test
    fun eachMissingWordIsListedOnceInTheOrderItIsFirstUsed() {
        val exercises = listOf(
            Exercise(ExerciseType.TRANSLATE_TO_CZECH, "x", answer = "Pivo, víno."),
            Exercise(ExerciseType.TRANSLATE_TO_CZECH, "y", answer = "Víno, pivo, čaj."),
        )

        assertEquals(listOf("pivo", "víno", "čaj"), WordCoverage.missing(lesson(exercises, emptyList())))
    }

    @Test
    fun tokensIgnoreDigitsBlanksAndPunctuation() {
        assertEquals(listOf("dám", "si", "kávu"), WordCoverage.tokens("Dám si kávu."))
        assertEquals(listOf("ona", "doma"), WordCoverage.tokens("Ona ___ doma 3?"))
        assertEquals(emptyList(), WordCoverage.tokens("123 ... ___"))
    }
}
