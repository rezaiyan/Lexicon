package domain.word.model

/** Forgotten more often than recovered since, and not Known yet: worth a bit of extra practice. */
val Word.isShaky: Boolean
    get() = easeFactor < SHAKY_EASE && LearningStage.fromLevel(level) != LearningStage.KNOWN

/** One slip takes 0.2 off the starting ease of 2.5; the margin absorbs float rounding on the way back. */
private const val SHAKY_EASE = 2.45f

enum class PracticeMode { WordRush, Listening, Partner }

/** What the Practice tab offers, from the words themselves, so it also works offline. */
data class PracticePicks(
    val shakyCount: Int = 0,
    /** The shaky words forgotten most, hardest first. */
    val hardest: List<Word> = emptyList(),
    /** Some of the learner's own words to dress the tiles with; the hardest when there are any. */
    val samples: List<Word> = emptyList(),
) {
    /**
     * The mode that suits today: shaky words want the quick game, steady ones want using out loud.
     * Null when no mode is available yet.
     */
    fun suggest(canPlay: Boolean, hasVoice: Boolean): PracticeMode? = when {
        canPlay && (shakyCount > 0 || !hasVoice) -> PracticeMode.WordRush
        hasVoice && canPlay -> PracticeMode.Partner
        hasVoice && samples.isNotEmpty() -> PracticeMode.Listening
        else -> null
    }

    companion object {
        const val HARDEST_SIZE = 5
        private const val SAMPLES = 3

        fun of(words: List<Word>): PracticePicks {
            val shaky = words.filter { it.isShaky }
                .sortedWith(compareBy({ it.easeFactor }, { it.level }, { it.id }))
            return PracticePicks(
                shakyCount = shaky.size,
                hardest = shaky.take(HARDEST_SIZE),
                samples = (shaky + words.sortedByDescending { it.lastReviewDate }).distinctBy { it.id }.take(SAMPLES),
            )
        }
    }
}
