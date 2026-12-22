package feature.study.celebration

import app.cash.turbine.test
import core.common.Try
import domain.analytics.model.WeeklyReport
import domain.celebration.model.CelebrationPrefs
import domain.celebration.model.KnownWordMilestones
import domain.celebration.usecase.CountKnownWordsUseCase
import domain.celebration.usecase.GetWeeklyRecapUseCase
import domain.celebration.usecase.MarkRecapSeenUseCase
import domain.celebration.usecase.ObserveCelebrationPrefsUseCase
import domain.celebration.usecase.PassMilestoneUseCase
import domain.word.model.Word
import fakes.FakeAnalyticsStatsRepository
import fakes.FakeAnalyticsTracker
import fakes.FakeCelebrationRepository
import fakes.FakeWordRepository
import fakes.fakeGetDailyWidgetDataUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import presentation.ViewModelTestBase
import utils.Language

class CelebrationViewModelTest : ViewModelTestBase() {

    private val sunday = LocalDate(2026, 12, 20)
    private val thisWeek = WeeklyReport(
        cardsReviewed = 40,
        previousWeekCardsReviewed = 0,
        changePercent = null,
        accuracyPercent = 80.0,
        wordsMastered = 3,
        totalStudyTimeMs = 0,
        sessionsCount = 4,
        bestDay = null,
        weekStartDate = "2026-12-14",
        weekEndDate = "2026-12-20",
    )

    private val words = FakeWordRepository()
    private val stats = FakeAnalyticsStatsRepository(Try.success(thisWeek))

    private fun known(count: Int) {
        words.storedWords = (1..count).map {
            Word(it, "w$it", "t$it", "", Language.ENGLISH, Language.GERMAN, level = 6, nextReviewDate = 0L)
        }.toMutableList()
    }

    private fun createViewModel(
        celebrations: FakeCelebrationRepository = FakeCelebrationRepository(),
        today: LocalDate = LocalDate(2026, 12, 23),
    ) = CelebrationViewModel(
        useCases = CelebrationUseCases(
            observePrefs = ObserveCelebrationPrefsUseCase(celebrations),
            countKnownWords = CountKnownWordsUseCase(words),
            passMilestone = PassMilestoneUseCase(celebrations),
            getWeeklyRecap = GetWeeklyRecapUseCase(stats) { today },
            markRecapSeen = MarkRecapSeenUseCase(celebrations),
        ),
        refreshWidget = fakeGetDailyWidgetDataUseCase(words),
        analyticsTracker = FakeAnalyticsTracker(),
    )

    private suspend fun milestoneAfter(vm: CelebrationViewModel, before: Int, after: Int): Int? {
        var milestone: Int? = null
        vm.effects.test {
            known(before)
            vm.onReviewOpened()
            known(after)
            vm.onReviewClosed()
            milestone = (awaitItem() as CelebrationEffect.ReviewSettled).milestone
        }
        return milestone
    }

    @Test
    fun `the review that reaches a milestone celebrates it once`() = runTest {
        val vm = createViewModel()

        assertEquals(50, milestoneAfter(vm, before = 48, after = 51))
        // Slipped below and back: not again
        assertNull(milestoneAfter(vm, before = 49, after = 50))
        assertNull(milestoneAfter(vm, before = 51, after = 60))
    }

    @Test
    fun `words synced from another device before a review are no milestone`() = runTest {
        val vm = createViewModel()
        known(0)
        vm.onReviewOpened()

        assertNull(milestoneAfter(vm, before = 320, after = 321))
    }

    @Test
    fun `a rating is asked for once and only after a win that went well`() = runTest {
        val vm = createViewModel()

        known(1)
        vm.onReviewOpened()
        vm.onReviewClosed(wentWell = false)
        assertFalse(vm.takeRatingWin(finishedStreak = 7), "a bad round")

        vm.onReviewOpened()
        vm.onReviewClosed(wentWell = true)
        assertFalse(vm.takeRatingWin(finishedStreak = 6), "no win")

        vm.onReviewOpened()
        vm.onReviewClosed(wentWell = true)
        assertTrue(vm.takeRatingWin(finishedStreak = 7))
        assertFalse(vm.takeRatingWin(finishedStreak = 7), "already asked")

        vm.onReviewOpened()
        known(50)
        vm.onReviewClosed(wentWell = true)
        assertTrue(vm.takeRatingWin(finishedStreak = null), "50 known words")
    }

    @Test
    fun `switched off nothing is shown and a passed milestone stays passed`() = runTest {
        val celebrations = FakeCelebrationRepository(CelebrationPrefs(enabled = false))
        val vm = createViewModel(celebrations, today = sunday)

        assertNull(vm.currentState.recap)
        assertNull(milestoneAfter(vm, before = 9, after = 10))
        assertEquals(10, celebrations.prefs.value.topMilestone)
    }

    @Test
    fun `the highest of several milestones counts`() {
        assertEquals(50, KnownWordMilestones.passed(before = 5, now = 60, top = 0))
        assertEquals(1_000, KnownWordMilestones.passed(before = 999, now = 1_000, top = 500))
    }

    @Test
    fun `the recap waits on Sunday and Monday until it was opened`() = runTest {
        val celebrations = FakeCelebrationRepository()
        assertNull(createViewModel(celebrations, today = LocalDate(2026, 12, 22)).currentState.recap)
        assertNotNull(createViewModel(celebrations, today = LocalDate(2026, 12, 21)).currentState.recap)
        assertEquals(listOf(sunday), stats.requestedDays.distinct())

        val vm = createViewModel(celebrations, today = sunday)
        vm.effects.test {
            vm.openRecap()
            assertEquals(CelebrationEffect.ShowRecap(thisWeek), awaitItem())
        }
        assertNull(vm.currentState.recap)
        assertNull(createViewModel(celebrations, today = sunday).currentState.recap)
    }

    @Test
    fun `no recap for an empty week or for another week than this one`() = runTest {
        stats.weeklyReport = Try.success(thisWeek.copy(cardsReviewed = 0))
        assertNull(createViewModel(today = sunday).currentState.recap)

        stats.weeklyReport = Try.success(thisWeek.copy(weekStartDate = "2026-12-21"))
        assertNull(createViewModel(today = sunday).currentState.recap)
    }

    @Test
    fun `the Sunday push opens the recap on a later day too`() = runTest {
        val vm = createViewModel()
        vm.effects.test {
            vm.openRecapFromPush()
            assertEquals(CelebrationEffect.ShowRecap(thisWeek), awaitItem())
        }
    }
}
