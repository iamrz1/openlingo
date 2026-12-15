package dev.openlingo.shared.lesson

enum class Verdict {
    CORRECT,

    /** The letters match once diacritics are ignored, e.g. "kavu" for "kávu". */
    DIACRITICS,
    WRONG,
}

/** AnswerChecker compares a typed answer with the expected one without calling the AI. */
object AnswerChecker {
    private val diacritics = mapOf(
        'á' to 'a', 'ä' to 'a', 'č' to 'c', 'ď' to 'd', 'é' to 'e', 'ě' to 'e', 'ë' to 'e',
        'í' to 'i', 'ň' to 'n', 'ó' to 'o', 'ö' to 'o', 'ř' to 'r', 'š' to 's', 'ť' to 't',
        'ú' to 'u', 'ů' to 'u', 'ü' to 'u', 'ý' to 'y', 'ž' to 'z',
    )

    fun check(expected: String, given: String): Verdict {
        val want = normalize(expected)
        val got = normalize(given)
        return when {
            got.isEmpty() -> Verdict.WRONG
            got == want -> Verdict.CORRECT
            stripDiacritics(got) == stripDiacritics(want) -> Verdict.DIACRITICS
            else -> Verdict.WRONG
        }
    }

    /** normalize lowercases, drops punctuation and collapses whitespace. */
    internal fun normalize(text: String): String =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    internal fun stripDiacritics(text: String): String = text.map { diacritics[it] ?: it }.joinToString("")
}
