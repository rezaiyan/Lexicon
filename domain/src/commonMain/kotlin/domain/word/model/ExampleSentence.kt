package domain.word.model

/**
 * A word's example with the word found in it, so the card can mark it or leave a gap for it.
 * [meaning] is whatever else the note says, usually the sentence's translation.
 */
data class ExampleSentence(val before: String, val match: String, val after: String, val meaning: String?) {

    companion object {
        private const val MIN_STEM = 4
        private const val STEM_SHARE = 0.7
        private const val MAX_ENDING = 4

        /** Scripts from here on are written without spaces, so a word has no visible edges. */
        private const val FIRST_CJK = '\u2E80'
        private val ARTICLES = setOf(
            "the", "a", "an", "to", "der", "die", "das", "ein", "eine", "le", "la", "les", "un", "une",
            "el", "los", "las", "una", "il", "lo", "gli", "o", "os", "as", "um", "uma", "de", "het", "een",
        )

        /** null when the note has no sentence with [word] in it. */
        fun of(word: Word): ExampleSentence? {
            val term = word.originalWord.substringBefore('(').trim().lowercase().withoutArticle()
            if (term.isEmpty()) return null
            val lines = word.description.lines().map { it.trim() }.filter { it.isNotEmpty() }
            lines.forEachIndexed { index, line ->
                val range = line.find(term) ?: line.findInflected(term) ?: return@forEachIndexed
                // The word alone is not a sentence.
                if (line.tokens().size > 1 || line.isUnspaced(range)) {
                    return ExampleSentence(
                        before = line.substring(0, range.first),
                        match = line.substring(range),
                        after = line.substring(range.last + 1),
                        meaning = lines.filterIndexed { i, _ -> i != index }.joinToString("\n").ifEmpty { null },
                    )
                }
            }
            return null
        }

        private fun String.withoutArticle(): String =
            if (substringBefore(' ') in ARTICLES && ' ' in this) substringAfter(' ').trim() else this

        private fun String.isUnspaced(range: IntRange): Boolean =
            this[range.first] >= FIRST_CJK && length > range.last - range.first + 1

        /** The term exactly as saved, as a whole word. */
        private fun String.find(term: String): IntRange? {
            var start = indexOf(term, ignoreCase = true)
            while (start >= 0) {
                val end = start + term.length
                val whole = term.first() >= FIRST_CJK ||
                    (getOrNull(start - 1)?.isLetter() != true && getOrNull(end)?.isLetter() != true)
                if (whole) return start until end
                start = indexOf(term, start + 1, ignoreCase = true)
            }
            return null
        }

        /** A word that shares the term's stem: "bestelle" for "bestellen". Strict, a wrong gap is worse than none. */
        private fun String.findInflected(term: String): IntRange? {
            if (' ' in term) return null
            val stem = maxOf(MIN_STEM, kotlin.math.ceil(term.length * STEM_SHARE).toInt())
            return tokens().firstOrNull { range ->
                range.last - range.first + 1 <= term.length + MAX_ENDING &&
                    substring(range).commonPrefixWith(term, ignoreCase = true).length >= stem
            }
        }

        private fun String.tokens(): List<IntRange> = buildList {
            var start = -1
            for (i in 0..this@tokens.length) {
                val inWord = this@tokens.getOrNull(i)?.isLetter() == true
                if (inWord && start < 0) start = i
                if (!inWord && start >= 0) {
                    add(start until i)
                    start = -1
                }
            }
        }
    }
}
