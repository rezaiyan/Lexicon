package domain.word.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import utils.Language

class TodayPathTest {

    private fun path(reviews: Int = 0, newToday: Int = 0, catchUpDays: Int = 0, learned: Int = 10, done: Int = 0) =
        TodayPath.of(
            DailyPlan(
                words = List(reviews + newToday) { word(it) }, reviews = reviews, newToday = newToday, waiting = 0,
                pace = 10, catchUpDays = catchUpDays, learned = learned, doneToday = done,
            ),
        )

    private fun word(id: Int) = Word(
        id = id, originalWord = "w$id", translation = "t$id", description = "",
        sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN, nextReviewDate = 0L,
    )

    @Test
    fun `the day is done once reviews and new words are`() {
        assertFalse(path(reviews = 1).isDayDone)
        assertFalse(path(newToday = 1).isDayDone)
        assertTrue(path().isDayDone)
        assertTrue(path(catchUpDays = 3).isDayDone)
    }

    @Test
    fun `minutes count reviews and new words together`() {
        // 12 reviews at 4 a minute and 5 new ones at 2.5 a minute
        assertEquals(5, path(reviews = 12, newToday = 5).minutesLeft)
    }

    @Test
    fun `rounds are counted over the whole day`() {
        assertEquals(ReviewRound(number = 1, total = 3), path(reviews = 30).round)
        assertEquals(ReviewRound(number = 2, total = 3), path(reviews = 20, done = 10).round)
    }

    @Test
    fun `nothing learned yet with new words lined up is the first day`() {
        assertTrue(path(newToday = 5, learned = 0).isFirstDay)
        assertFalse(path(newToday = 5, learned = 1).isFirstDay)
    }
}
