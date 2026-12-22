package domain.word.model

import domain.settings.model.ReviewSettings
import kotlin.math.max
import kotlin.math.min

/**
 * The scheduler: what a rating does to a word. Pure, so the review buttons can say when a word
 * returns with the same code that then schedules it.
 */
object SpacedRepetition {
    const val FORGOT = 0
    const val REMEMBERED = 1

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24 * 60 * MINUTE_MS

    /** Per level: minutes for levels 0 and 1, days from level 2 on. */
    private val LEVEL_INTERVALS = listOf(1, 10, 1, 3, 7, 14, 30)
    private val SETTINGS = ReviewSettings.BALANCED

    /** [word] as it is after answering with [quality] (0 = forgot, 1 or more = remembered). */
    fun review(word: Word, quality: Int, nowMillis: Long): Word {
        val next = if (quality == FORGOT) forgot(word) else remembered(word)
        val unit = if (next.level <= 1) MINUTE_MS else DAY_MS
        return next.copy(lastReviewDate = nowMillis, nextReviewDate = nowMillis + next.interval * unit)
    }

    /** Minutes until [word] returns when answered with [quality]. */
    fun minutesUntilReturn(word: Word, quality: Int): Long =
        review(word, quality, nowMillis = 0).nextReviewDate / MINUTE_MS

    /** Drops back and starts the level again. */
    private fun forgot(word: Word): Word {
        val level = max(0, word.level - SETTINGS.forgotPenalty)
        return word.copy(
            level = level,
            repetitions = 0,
            interval = LEVEL_INTERVALS[level],
            easeFactor = max(1.3f, word.easeFactor - 0.2f),
        )
    }

    private fun remembered(word: Word): Word {
        val repetitions = word.repetitions + 1
        if (repetitions >= SETTINGS.successesToAdvance && word.level < LearningStage.MAX_LEVEL) {
            val level = word.level + 1
            return word.copy(
                level = level,
                repetitions = 0,
                interval = LEVEL_INTERVALS[level],
                easeFactor = min(2.5f, word.easeFactor + 0.1f),
            )
        }
        return word.copy(
            repetitions = repetitions,
            interval = if (word.level == LearningStage.MAX_LEVEL) {
                min((word.interval * word.easeFactor).toInt(), 365)
            } else {
                LEVEL_INTERVALS[word.level]
            },
        )
    }
}
