package domain.word.model

import domain.word.model.TodayPath.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TodayPathTest {

    private fun plan(reviews: Int = 0, newToday: Int = 0, catchUpDays: Int = 0, learned: Int = 10) = DailyPlan(
        words = emptyList(), reviews = reviews, newToday = newToday, waiting = 0, pace = 10,
        catchUpDays = catchUpDays, learned = learned,
    )

    @Test
    fun `reviews come first then new words then using them`() {
        val path = TodayPath.of(plan(reviews = 12, newToday = 5), usedToday = false)

        assertEquals(listOf(Step.Next, Step.Later, Step.Later), listOf(path.review, path.meet, path.use))
        assertEquals(3, path.reviewMinutes)
        assertEquals(2, path.meetMinutes)
        assertFalse(path.isDayDone)
    }

    @Test
    fun `new words are next once reviews are done`() {
        val path = TodayPath.of(plan(newToday = 5), usedToday = false)

        assertEquals(Step.Done, path.review)
        assertEquals(Step.Next, path.meet)
    }

    @Test
    fun `catching up pauses new words and the day can still be done`() {
        val path = TodayPath.of(plan(catchUpDays = 3), usedToday = true)

        assertEquals(Step.Paused, path.meet)
        assertTrue(path.isDayDone)
    }

    @Test
    fun `the day is done only after using the words`() {
        assertFalse(TodayPath.of(plan(), usedToday = false).isDayDone)
        assertEquals(Step.Next, TodayPath.of(plan(), usedToday = false).use)
        assertTrue(TodayPath.of(plan(), usedToday = true).isDayDone)
    }

    @Test
    fun `nothing learned yet with new words lined up is the first day`() {
        assertTrue(TodayPath.of(plan(newToday = 5, learned = 0), usedToday = false).isFirstDay)
        assertFalse(TodayPath.of(plan(newToday = 5, learned = 1), usedToday = false).isFirstDay)
    }
}
