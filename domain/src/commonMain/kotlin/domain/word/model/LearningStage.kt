package domain.word.model

/**
 * The four stages a learner sees. Scheduling still runs on seven levels (0-6); each stage covers a
 * range of them.
 */
enum class LearningStage(val levels: IntRange) {
    NEW(0..0),
    LEARNING(1..2), // back within a day
    STRONG(3..5), // back in 3 days to 2 weeks
    KNOWN(6..6); // back in a month or more

    companion object {
        /** Highest scheduling level, reached when a word is [KNOWN]. */
        const val MAX_LEVEL = 6

        fun fromLevel(level: Int): LearningStage = entries.find { level in it.levels } ?: NEW
    }
}
