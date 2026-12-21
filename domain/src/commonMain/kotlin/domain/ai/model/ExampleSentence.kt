package domain.ai.model

/** A short sentence using a saved word, with its translation in the learner's language. */
data class ExampleSentence(val sentence: String, val translation: String) {
    /** How it is kept in the word's note: the sentence, then its translation on the next line. */
    fun asNote(): String = listOf(sentence, translation).filter { it.isNotBlank() }.joinToString("\n")
}
