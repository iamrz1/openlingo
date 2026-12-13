package dev.openlingo.shared.lesson

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerCheckerTest {
    @Test
    fun ignoresCaseSpacingAndPunctuation() {
        assertEquals(Verdict.CORRECT, AnswerChecker.check("Jsem doma.", "  jsem   DOMA "))
        assertEquals(Verdict.CORRECT, AnswerChecker.check("Dobrý den!", "dobrý den"))
    }

    @Test
    fun flagsMissingDiacriticsInsteadOfFailingThem() {
        assertEquals(Verdict.DIACRITICS, AnswerChecker.check("Dám si kávu.", "dam si kavu"))
        assertEquals(Verdict.DIACRITICS, AnswerChecker.check("řeka", "reka"))
    }

    @Test
    fun wrongLettersAreWrong() {
        assertEquals(Verdict.WRONG, AnswerChecker.check("kávu", "káva"))
        assertEquals(Verdict.WRONG, AnswerChecker.check("je", "jsem"))
    }

    @Test
    fun emptyAnswerIsWrong() {
        assertEquals(Verdict.WRONG, AnswerChecker.check("je", "   "))
        assertEquals(Verdict.WRONG, AnswerChecker.check("je", "?!"))
    }
}
