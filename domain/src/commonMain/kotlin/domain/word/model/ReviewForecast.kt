package domain.word.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The days ahead as the daily plan will hand them out, so Insights shows the same numbers as Today.
 *
 * @property dueNow what is left of today's plan (reviews and new words), never the whole pile
 * @property days today and the following days in order: each day's reviews capped at the pace's cap
 *   (the rest carry over), plus new words at the pace on days that aren't catching up
 */
data class ReviewForecast(val dueNow: Int, val days: List<ForecastDay>) {

    companion object {
        const val DAYS = 7

        fun planned(words: List<Word>, pace: Int, now: Instant, zone: TimeZone): ReviewForecast {
            val nowMs = now.toEpochMilliseconds()
            val today = now.toLocalDateTime(zone).date
            val plan = DailyPlan.today(words, pace, nowMs, zone)
            val cap = DailyPlan.reviewCap(pace)
            val coming = IntArray(DAYS)
            words.filter { it.lastReviewDate != 0L && it.nextReviewDate > nowMs }.forEach {
                // Due later today lands in tomorrow's plan: today's plan only takes what is due now.
                val dueDay = Instant.fromEpochMilliseconds(it.nextReviewDate).toLocalDateTime(zone).date
                val offset = maxOf(1, today.daysUntil(dueDay))
                if (offset < DAYS) coming[offset]++
            }
            val counts = IntArray(DAYS)
            counts[0] = plan.words.size
            var carry = plan.leftBehind
            var waiting = plan.waiting
            for (day in 1 until DAYS) {
                val load = coming[day] + carry
                val reviews = minOf(load, cap)
                carry = load - reviews
                val started = if (carry > 0) 0 else minOf(pace, waiting)
                waiting -= started
                counts[day] = reviews + started
            }
            return ReviewForecast(
                dueNow = plan.words.size,
                days = counts.mapIndexed { offset, reviews ->
                    ForecastDay(today.plus(DatePeriod(days = offset)), reviews)
                },
            )
        }

        private fun LocalDate.daysUntil(other: LocalDate): Int = (other.toEpochDays() - toEpochDays()).toInt()
    }
}

data class ForecastDay(val date: LocalDate, val reviews: Int)
