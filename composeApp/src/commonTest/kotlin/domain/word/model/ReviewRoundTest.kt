package domain.word.model

import kotlin.test.Test
import kotlin.test.assertEquals
import utils.Language

class ReviewRoundTest {

    private fun plan(left: Int, done: Int = 0) = DailyPlan(
        words = List(left) {
            Word(
                id = it, originalWord = "w$it", translation = "t", description = "", nextReviewDate = 0L,
                sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN,
            )
        },
        reviews = left, newToday = 0, waiting = 0, pace = 10, catchUpDays = 0, doneToday = done,
    )

    @Test
    fun `thirty words are three rounds and each one counts on`() {
        val first = ReviewRound.next(plan(left = 30))
        val second = ReviewRound.next(plan(left = 20, done = 10), previous = first)

        assertEquals(ReviewRound(1, 3), first)
        assertEquals(ReviewRound(2, 3), second)
        assertEquals(ReviewRound(3, 3), ReviewRound.next(plan(left = 10, done = 20), previous = second))
    }

    @Test
    fun `coming back later the same day picks up the count`() {
        assertEquals(ReviewRound(2, 3), ReviewRound.next(plan(left = 20, done = 10)))
    }

    @Test
    fun `a few extra words join the last round`() {
        assertEquals(1, plan(left = 14).roundsLeft)
        assertEquals(14, plan(left = 14).nextRoundSize)
        assertEquals(2, plan(left = 25).roundsLeft)
    }
}
