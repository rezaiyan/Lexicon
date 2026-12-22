package domain.word.model

/** How a review card asks for its word. */
enum class CardKind {
    /** Read the word, recall the meaning. */
    Read,

    /** Hear the word, recall the meaning. */
    Listen,

    /** Find the word that fits its example sentence. */
    Gap;

    companion object {
        private const val LISTEN_FROM_LEVEL = 2
        private const val GAP_FROM_LEVEL = 3

        /**
         * The harder ways of asking open up as a word gets stronger, and take turns by [position] in
         * the round. [canListen]: a voice for the word's language is ready to speak.
         */
        fun pick(word: Word, position: Int, canListen: Boolean): CardKind {
            val open = buildList {
                add(Read)
                if (canListen && word.level >= LISTEN_FROM_LEVEL) add(Listen)
                if (word.level >= GAP_FROM_LEVEL && ExampleSentence.of(word) != null) add(Gap)
            }
            return open[position % open.size]
        }
    }
}
