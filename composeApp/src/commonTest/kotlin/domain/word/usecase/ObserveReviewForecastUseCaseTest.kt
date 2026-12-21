package domain.word.usecase

import domain.word.model.Word
import fakes.FakeWordRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toInstant
import utils.Language
import kotlin.test.Test
import kotlin.test.assertEquals

class ObserveReviewForecastUseCaseTest {

    // Fixed offset: wasmJs tests ship no tz database, so named zones throw there.
    private val zone = UtcOffset(hours = 2).asTimeZone()
    private val now = LocalDateTime(2026, 10, 23, 18, 0).toInstant(zone)
    private val repository = FakeWordRepository()
    private fun useCase(pace: Int = 10) =
        ObserveReviewForecastUseCase(repository, flowOf(pace), now = { now }, timeZone = { zone })

    private fun at(day: Int, hour: Int) = LocalDateTime(2026, 10, day, hour, 0).toInstant(zone).toEpochMilliseconds()

    @Test
    fun `forecast buckets learned words by local day and later today counts for tomorrow`() = runTest {
        repository.storedWords = mutableListOf(
            learned(1, due = at(20, 9)), // overdue
            learned(2, due = at(23, 17)), // due earlier today
            learned(3, due = at(23, 23)), // later today: tomorrow's plan
            learned(4, due = at(24, 0)),
            learned(5, due = at(24, 12)),
            learned(6, due = at(29, 8)), // last day of the window
            learned(7, due = at(30, 8)), // beyond the window
        )

        val forecast = useCase()(Unit).first()

        assertEquals(2, forecast.dueNow)
        assertEquals((23..29).map { LocalDate(2026, 10, it) }, forecast.days.map { it.date })
        assertEquals(listOf(2, 3, 0, 0, 0, 0, 1), forecast.days.map { it.reviews })
    }

    @Test
    fun `a big pile of new words starts at the pace instead of all being due now`() = runTest {
        repository.storedWords = (1..25).map { fresh(it) }.toMutableList()

        val forecast = useCase(pace = 10)(Unit).first()

        assertEquals(10, forecast.dueNow)
        assertEquals(listOf(10, 10, 5, 0, 0, 0, 0), forecast.days.map { it.reviews })
    }

    @Test
    fun `a backlog is spread over capped days and new words wait until it is cleared`() = runTest {
        repository.storedWords = ((1..70).map { learned(it, due = at(20, 9)) } + (100..104).map { fresh(it) })
            .toMutableList()

        val forecast = useCase(pace = 10)(Unit).first()

        assertEquals(listOf(30, 30, 10 + 5, 0, 0, 0, 0), forecast.days.map { it.reviews })
    }

    @Test
    fun `forecast when library is empty has seven empty days`() = runTest {
        val forecast = useCase()(Unit).first()

        assertEquals(0, forecast.dueNow)
        assertEquals(7, forecast.days.size)
        assertEquals(0, forecast.days.sumOf { it.reviews })
    }

    private fun fresh(id: Int) = word(id, due = at(23, 10), lastReview = 0L)

    private fun learned(id: Int, due: Long) = word(id, due = due, lastReview = at(19, 9))

    private fun word(id: Int, due: Long, lastReview: Long) = Word(
        id = id,
        originalWord = "w$id",
        translation = "t$id",
        description = "",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = Language.GERMAN,
        nextReviewDate = due,
        lastReviewDate = lastReview,
        interval = 3,
        repetitions = 3,
        level = 2,
    )
}
