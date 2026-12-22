package domain.word.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import utils.Language

class DailyPlanTest {

    private val day = 86_400_000L
    private val now = 100 * day + 12 * 3_600_000L
    private val midnight = 100 * day

    private fun word(
        id: Int,
        lastReview: Long = 0L,
        next: Long = now,
        interval: Int = 0,
        level: Int = 0,
        repetitions: Int = 0,
        added: Long = id.toLong(),
    ) = Word(
        id = id, originalWord = "w$id", translation = "t$id", description = "",
        sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN,
        level = level, interval = interval, repetitions = repetitions,
        lastReviewDate = lastReview, nextReviewDate = next, dateAdded = added,
    )

    private fun newWords(count: Int, from: Int = 1) = (from until from + count).map { word(it) }

    private fun learned(id: Int, interval: Int, level: Int = 2, next: Long = now - day) =
        word(id, lastReview = now - 3 * day, next = next, interval = interval, level = level, repetitions = 3)

    @Test
    fun `a big import waits in reserve and only the pace starts today`() {
        val plan = DailyPlan.of(newWords(500), pace = 10, nowMillis = now, startOfDay = midnight)

        assertEquals(10, plan.newToday)
        assertEquals(490, plan.waiting)
        assertEquals((1..10).toList(), plan.words.map { it.id })
        assertEquals(49, plan.daysToStartWaiting)
    }

    @Test
    fun `suggestions follow the pace and shrink while catching up`() {
        fun suggested(words: List<Word>, pace: Int) = DailyPlan.of(words, pace, now, midnight).suggestionCount

        assertEquals(10, suggested(newWords(3), pace = 5))
        assertEquals(20, suggested(newWords(3), pace = 30))
        assertEquals(5, suggested((1..100).map { learned(it, interval = 3) }, pace = 30))
    }

    @Test
    fun `words started today use up the pace`() {
        val startedToday = (1..7).map {
            word(it, lastReview = midnight + 1, next = now + day, interval = 1, repetitions = 1)
        }
        val plan = DailyPlan.of(startedToday + newWords(20, from = 100), 10, now, midnight)

        assertEquals(3, plan.newToday)
    }

    @Test
    fun `reviews come before new words with fragile ones first after a warm-up`() {
        val words = listOf(
            learned(1, interval = 30, level = 5),
            learned(2, interval = 2, level = 1),
            learned(3, interval = 20, level = 4),
            learned(4, interval = 1, level = 1),
            learned(5, interval = 10, level = 3),
            learned(6, interval = 5, level = 2, next = now + day),
        ) + newWords(2, from = 10)

        val plan = DailyPlan.of(words, pace = 10, nowMillis = now, startOfDay = midnight)

        assertEquals(listOf(1, 3, 4, 2, 5, 10, 11), plan.words.map { it.id })
        assertEquals(5, plan.reviews)
    }

    @Test
    fun `far behind caps reviews and pauses new words until caught up`() {
        val behind = (1..95).map { learned(it, interval = it) }
        val plan = DailyPlan.of(behind + newWords(40, from = 500), 10, now, midnight)

        assertTrue(plan.isCatchingUp)
        assertEquals(30, plan.reviews)
        assertEquals(4, plan.catchUpDays)
        assertEquals(0, plan.newToday)
        assertEquals(40, plan.waiting)
        assertEquals(8, plan.daysToStartWaiting)
        assertEquals(listOf(30, 30, 30, 5), plan.catchUpSchedule)
        assertEquals(30, plan.reviewsTomorrow)
        assertEquals(0, plan.newTomorrow)
    }

    @Test
    fun `catch-up days count words that fall due tomorrow`() {
        val behind = (1..55).map { learned(it, interval = it) }
        val comingTomorrow = learned(100, interval = 4, next = midnight + day + day / 2)
        val plan = DailyPlan.of(behind + comingTomorrow, 10, now, midnight)

        assertEquals(listOf(30, 26), plan.catchUpSchedule)
        assertEquals(26, plan.reviewsTomorrow)
    }

    @Test
    fun `tomorrow counts words due by tomorrow night and the pace of new ones`() {
        val words = listOf(
            learned(1, interval = 3, next = now + day / 2),
            learned(2, interval = 3, next = midnight + day + day / 2),
            learned(3, interval = 9, next = now + 3 * day),
        ) + newWords(25, from = 10)
        val plan = DailyPlan.of(words, pace = 10, nowMillis = now, startOfDay = midnight)

        assertEquals(3, plan.learned)
        assertEquals(2, plan.reviewsTomorrow)
        assertEquals(10, plan.newTomorrow)
        assertTrue(plan.catchUpSchedule.isEmpty())
    }

    @Test
    fun `reviews done today count against the cap so the day can be finished`() {
        val doneToday = (1..30).map {
            word(it, lastReview = midnight + 60_000L, next = now + day, interval = 3, level = 2, repetitions = 3)
        }
        val stillDue = (100..164).map { learned(it, interval = it) }
        val plan = DailyPlan.of(doneToday + stillDue, 10, now, midnight)

        assertEquals(0, plan.words.size)
        assertEquals(3, plan.catchUpDays)
    }

    @Test
    fun `a normal day is not catching up`() {
        val plan = DailyPlan.of((1..12).map { learned(it, interval = it) }, 10, now, midnight)

        assertFalse(plan.isCatchingUp)
        assertEquals(12, plan.reviews)
    }
}
