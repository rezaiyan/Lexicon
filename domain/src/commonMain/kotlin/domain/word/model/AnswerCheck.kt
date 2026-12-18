package domain.word.model

/**
 * Whether a typed answer means the saved translation. Lenient the way a teacher is: case,
 * punctuation, a leading article or "to", and one typo in a longer word don't count; any one of
 * several meanings ("bank, shore") is enough.
 */
object AnswerCheck {
    private const val TYPO_MIN_LENGTH = 5
    private val SEPARATORS = Regex("""[,;/]| or """)
    private val FILLERS = setOf(
        "the", "a", "an", "to", "der", "die", "das", "ein", "eine", "le", "la", "les", "un", "une",
        "el", "los", "las", "una",
    )

    fun matches(typed: String, translation: String): Boolean {
        val answer = typed.normalized()
        if (answer.isEmpty()) return false
        return translation.split(SEPARATORS).map { it.normalized() }.filter { it.isNotEmpty() }
            .any { it == answer || (it.length >= TYPO_MIN_LENGTH && distance(it, answer) <= 1) }
    }

    private fun String.normalized(): String =
        lowercase()
            .replace(Regex("""\([^)]*\)"""), " ")
            .filter { it.isLetterOrDigit() || it.isWhitespace() }
            .split(Regex("""\s+""")).filter { it.isNotEmpty() }
            .dropWhile { it in FILLERS }
            .joinToString(" ")

    /** Levenshtein distance; inputs are single words or short phrases. */
    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(previous[j + 1] + 1, current[j] + 1, previous[j] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }
}
