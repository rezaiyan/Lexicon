package domain.word.model

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/**
 * What today asks of the learner, so a big pile never shows up as one scary number:
 *
 * - Words never reviewed wait in reserve ([waiting]) and start at the learner's pace, [pace] a day,
 *   instead of all being "due" the moment they are added.
 * - Words already learned come first, the most fragile (shortest interval) first: after a break,
 *   those are the ones about to be lost. Two strong ones open the session as an easy start.
 * - When far behind, today's reviews are capped and new words pause until the learner has caught
 *   up ([catchUpDays]), so a break turns into a few light days, not a wall.
 *
 * [words] is the plan for the rest of today, in session order; [startedToday] counts what is
 * already done, so progress can be shown as a finishable bar.
 */
data class DailyPlan(
    val words: List<Word>,
    val reviews: Int,
    val newToday: Int,
    val waiting: Int,
    val pace: Int,
    /** Days of capped reviews left before the learner is back on track; 0 when not behind. */
    val catchUpDays: Int,
    /** Words reviewed at least once, ever: the ones the learner has met. */
    val learned: Int = 0,
    /** Reviews per day until caught up, today first while today still has some; empty when not behind. */
    val catchUpSchedule: List<Int> = emptyList(),
    /** What tomorrow asks, as far as known today. */
    val reviewsTomorrow: Int = 0,
    val newTomorrow: Int = 0,
    /** Words due now that today's cap leaves for the coming days. */
    val leftBehind: Int = 0,
    /** Words already reviewed or met today. */
    val doneToday: Int = 0,
) {
    /** Words in the next round: [pace] of them, or all that are left when that is only a few more. */
    val nextRoundSize: Int get() = roundSize(words.size, pace)

    /** Rounds left today, the next one included. */
    val roundsLeft: Int
        get() = generateSequence(words.size) { it - roundSize(it, pace) }.takeWhile { it > 0 }.count()

    val isCatchingUp: Boolean get() = catchUpDays > 0

    /** How many words to suggest at once: about what the learner starts soon, a handful while catching up. */
    val suggestionCount: Int
        get() = when {
            isCatchingUp -> SUGGESTIONS_CATCHING_UP
            pace <= SUGGESTIONS_MIN -> SUGGESTIONS_MIN
            else -> SUGGESTIONS_MAX
        }

    /** Days until every waiting word has started: catch-up first (new words pause), then [pace] a day. */
    val daysToStartWaiting: Int get() = if (pace <= 0) 0 else catchUpDays + (waiting + pace - 1) / pace

    companion object {
        /** Today's reviews stop at this many times the pace (never fewer than [MIN_REVIEW_CAP]). */
        const val REVIEW_CAP_FACTOR = 3
        const val MIN_REVIEW_CAP = 30

        /** Paces a learner can pick, words a day. */
        val PACE_OPTIONS = listOf(5, 10, 20, 30)

        private const val SUGGESTIONS_CATCHING_UP = 5
        private const val SUGGESTIONS_MIN = 10
        private const val SUGGESTIONS_MAX = 20

        /** Pace when the daily goal can't be read; the onboarding default. */
        const val DEFAULT_PACE = 10
        private const val WARM_UP = 2
        private const val DAY_MS = 86_400_000L

        /** A small overshoot stays in one round: "11 today" shouldn't end on a lone leftover card. */
        fun roundSize(left: Int, pace: Int): Int = if (left <= pace * 3 / 2) left else pace.coerceAtLeast(1)

        /** Most reviews a day holds at [pace]; the rest wait for the next days. */
        fun reviewCap(pace: Int): Int = maxOf(pace * REVIEW_CAP_FACTOR, MIN_REVIEW_CAP)

        /**
         * @param startOfDay local midnight today, epoch millis: words first reviewed since then count
         *   toward today's new words.
         */
        fun of(all: List<Word>, pace: Int, nowMillis: Long, startOfDay: Long): DailyPlan {
            val (fresh, learned) = all.partition { it.lastReviewDate == 0L }
            val reviewCap = reviewCap(pace)
            val due = learned.filter { it.nextReviewDate <= nowMillis }
                .sortedWith(compareBy({ it.interval }, { it.nextReviewDate }, { it.id }))
            // shortcut: "started today" is read from the scheduling fields (reviewed today, still at the
            // first step); a lapsed old word reviewed today can look new and use up one slot.
            val startedToday = learned.count {
                it.lastReviewDate >= startOfDay && it.repetitions <= 1 && it.interval <= 1
            }
            // Reviews already done today count against today's cap, so finishing it ends the day.
            val reviewedToday = learned.count { it.lastReviewDate >= startOfDay } - startedToday
            val reviewsLeft = (reviewCap - reviewedToday).coerceAtLeast(0)
            val behind = due.size - reviewsLeft
            val catchUpDays = when {
                behind <= 0 -> 0
                else -> (behind + reviewCap - 1) / reviewCap + if (reviewsLeft > 0) 1 else 0
            }
            val reviews = due.take(reviewsLeft).warmUpFirst()
            val allowance = if (catchUpDays > 0) 0 else (pace - startedToday).coerceAtLeast(0)
            val newToday = fresh.sortedWith(compareBy({ it.dateAdded }, { it.id })).take(allowance)
            val waiting = fresh.size - newToday.size
            // Tomorrow: what is left behind today plus what falls due by tomorrow night.
            val leftBehind = due.size - reviews.size
            val dueTomorrow = leftBehind +
                learned.count { it.nextReviewDate in (nowMillis + 1) until startOfDay + 2 * DAY_MS }
            // Catch-up days from tomorrow on start with dueTomorrow, so day 2 matches the Insights forecast.
            val schedule = if (behind <= 0) emptyList() else buildList {
                if (reviewsLeft > 0) add(reviews.size)
                var rest = dueTomorrow
                while (rest > 0) {
                    add(minOf(rest, reviewCap))
                    rest -= reviewCap
                }
            }
            return DailyPlan(
                words = reviews + newToday,
                reviews = reviews.size,
                newToday = newToday.size,
                waiting = waiting,
                pace = pace,
                catchUpDays = catchUpDays,
                learned = learned.size,
                catchUpSchedule = schedule,
                reviewsTomorrow = minOf(dueTomorrow, reviewCap),
                newTomorrow = if (dueTomorrow > reviewCap) 0 else minOf(pace, waiting),
                leftBehind = leftBehind,
                doneToday = learned.count { it.lastReviewDate >= startOfDay },
            )
        }

        /** Today's plan in [zone]: what [of] needs, with local midnight worked out. */
        fun today(all: List<Word>, pace: Int, nowMillis: Long, zone: TimeZone): DailyPlan {
            val midnight = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
                .atStartOfDayIn(zone).toEpochMilliseconds()
            return of(all, pace, nowMillis, midnight)
        }

        /** The two strongest words open the session: an easy start makes the rest easier to begin. */
        private fun List<Word>.warmUpFirst(): List<Word> {
            val strongest = sortedByDescending { it.level }.take(WARM_UP).filter { it.level >= 2 }
            return strongest + (this - strongest.toSet())
        }
    }
}
