package domain.celebration.model

/** When to ask for a store rating: after a round that went well and ended in a win, never otherwise. */
object RatingMoment {
    private const val STREAK = 7
    private const val KNOWN_WORDS = 50

    /** @param milestone known words just reached; @param finishedStreak the streak of a day just finished. */
    fun isDue(wentWell: Boolean, milestone: Int?, finishedStreak: Int?): Boolean =
        wentWell && (finishedStreak == STREAK || (milestone ?: 0) >= KNOWN_WORDS)
}
