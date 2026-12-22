package domain.word.model

import kotlin.math.ceil

/**
 * Today as three short steps instead of one count: review what you know, meet today's new words,
 * then use them once. The day is done when all three are, so "done" is something a learner can reach.
 */
data class TodayPath(
    val review: Step,
    val meet: Step,
    val use: Step,
    /** Nothing learned yet and new words lined up: the first-day card instead of the path. */
    val isFirstDay: Boolean,
    val plan: DailyPlan,
) {
    enum class Step { Done, Next, Later, Paused }

    val isDayDone: Boolean get() = review == Step.Done && meet.isSettled && use == Step.Done

    /** Rough minutes per step, for "about N min" next to each one. */
    val reviewMinutes: Int get() = minutes(plan.reviews, REVIEWS_PER_MINUTE)
    val meetMinutes: Int get() = minutes(plan.newToday, NEW_PER_MINUTE)

    /** Rough minutes for the next round. Reviews come first, so new words fill what they leave. */
    val roundMinutes: Int
        get() {
            val reviews = minOf(plan.reviews, plan.nextRoundSize)
            val new = plan.nextRoundSize - reviews
            return maxOf(1, ceil(reviews / REVIEWS_PER_MINUTE + new / NEW_PER_MINUTE).toInt())
        }

    companion object {
        const val USE_MINUTES = 2
        private const val REVIEWS_PER_MINUTE = 4.0
        private const val NEW_PER_MINUTE = 2.5

        private val Step.isSettled get() = this == Step.Done || this == Step.Paused

        fun of(plan: DailyPlan, usedToday: Boolean): TodayPath {
            val review = if (plan.reviews == 0) Step.Done else Step.Next
            val meet = when {
                plan.isCatchingUp -> Step.Paused
                plan.newToday == 0 -> Step.Done
                review == Step.Done -> Step.Next
                else -> Step.Later
            }
            val use = when {
                usedToday -> Step.Done
                review == Step.Done && meet.isSettled -> Step.Next
                else -> Step.Later
            }
            return TodayPath(
                review = review,
                meet = meet,
                use = use,
                isFirstDay = plan.learned == 0 && plan.newToday > 0,
                plan = plan,
            )
        }

        private fun minutes(count: Int, perMinute: Double): Int =
            if (count == 0) 0 else maxOf(1, ceil(count / perMinute).toInt())
    }
}
