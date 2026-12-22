package domain.word.model

import kotlin.math.ceil

/**
 * Today as something a learner can finish: a few short rounds, then the day is done. Playing or
 * talking afterwards is a bonus, never a condition.
 */
data class TodayPath(
    /** Nothing learned yet and new words lined up: the first-day card instead of the plan. */
    val isFirstDay: Boolean,
    val plan: DailyPlan,
) {
    val isDayDone: Boolean get() = plan.reviews == 0 && plan.newToday == 0

    /** The round about to start, counted over the whole day. */
    val round: ReviewRound get() = ReviewRound.next(plan)

    /** Rough minutes for everything left today. */
    val minutesLeft: Int get() = minutes(plan.reviews, plan.newToday)

    /** Rough minutes for the next round. Reviews come first, so new words fill what they leave. */
    val roundMinutes: Int
        get() {
            val reviews = minOf(plan.reviews, plan.nextRoundSize)
            return minutes(reviews, plan.nextRoundSize - reviews)
        }

    companion object {
        private const val REVIEWS_PER_MINUTE = 4.0
        private const val NEW_PER_MINUTE = 2.5

        fun of(plan: DailyPlan): TodayPath =
            TodayPath(isFirstDay = plan.learned == 0 && plan.newToday > 0, plan = plan)

        private fun minutes(reviews: Int, new: Int): Int =
            maxOf(1, ceil(reviews / REVIEWS_PER_MINUTE + new / NEW_PER_MINUTE).toInt())
    }
}
