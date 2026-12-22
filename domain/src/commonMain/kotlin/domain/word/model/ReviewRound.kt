package domain.word.model

/** Where a round sits in the day: "Round 1 of 3". */
data class ReviewRound(val number: Int, val total: Int) {
    companion object {
        /**
         * The round about to start. After [previous] it is simply the next one; otherwise what was
         * already done today says how far along the day is.
         */
        fun next(plan: DailyPlan, previous: ReviewRound? = null): ReviewRound {
            val done = previous?.number ?: (plan.doneToday / plan.pace.coerceAtLeast(1))
            return ReviewRound(number = done + 1, total = done + plan.roundsLeft.coerceAtLeast(1))
        }
    }
}
