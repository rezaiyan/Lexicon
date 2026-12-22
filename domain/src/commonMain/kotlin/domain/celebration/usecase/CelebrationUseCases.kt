package domain.celebration.usecase

import core.common.NoParamFlowUseCase
import core.common.NoParamUseCase
import core.common.Try
import core.common.UseCase
import core.common.getOrThrow
import domain.analytics.model.WeeklyReport
import domain.analytics.repository.IAnalyticsStatsRepository
import domain.celebration.model.CelebrationPrefs
import domain.celebration.model.KnownWordMilestones
import domain.celebration.repository.ICelebrationRepository
import domain.word.model.LearningStage
import domain.word.repository.IWordRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

class ObserveCelebrationPrefsUseCase(
    private val repository: ICelebrationRepository,
) : NoParamFlowUseCase<CelebrationPrefs> {
    override fun invoke(params: Unit): Flow<CelebrationPrefs> = repository.observe()
}

class SetCelebrationsEnabledUseCase(private val repository: ICelebrationRepository) : UseCase<Boolean, Unit> {
    override suspend fun invoke(params: Boolean): Try<Unit> = repository.setEnabled(params)
}

/** Known words in every language: the number milestones count. */
class CountKnownWordsUseCase(private val wordRepository: IWordRepository) : NoParamUseCase<Int> {
    override suspend fun invoke(params: Unit): Try<Int> = Try {
        wordRepository.getAllWords().first().count { LearningStage.fromLevel(it.level) == LearningStage.KNOWN }
    }
}

/**
 * The milestone passed while known words went from [Params.before] to [Params.now], or null. It is
 * recorded even when these moments are off, so switching them on later doesn't bring up old ones.
 */
class PassMilestoneUseCase(
    private val repository: ICelebrationRepository,
) : UseCase<PassMilestoneUseCase.Params, Int?> {
    data class Params(val before: Int, val now: Int)

    override suspend fun invoke(params: Params): Try<Int?> = Try {
        val prefs = repository.observe().first()
        val step = KnownWordMilestones.passed(params.before, params.now, prefs.topMilestone)
        if (step != null) repository.setTopMilestone(step).getOrThrow()
        step.takeIf { prefs.enabled }
    }
}

/** The recap of the week that ends, or last ended, on a Sunday. */
class GetWeeklyRecapUseCase(
    private val statsRepository: IAnalyticsStatsRepository,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : NoParamUseCase<WeeklyReport> {
    override suspend fun invoke(params: Unit): Try<WeeklyReport> = statsRepository.getWeeklyReport(lastSunday(today()))

    /** Monday of the week to offer on Today, as in [WeeklyReport.weekStartDate]; null from Tuesday to Saturday. */
    fun offeredWeek(): String? = today()
        .takeIf { it.dayOfWeek == DayOfWeek.SUNDAY || it.dayOfWeek == DayOfWeek.MONDAY }
        ?.let { lastSunday(it).minus(DatePeriod(days = DAYS_TO_MONDAY)).toString() }

    private fun lastSunday(day: LocalDate): LocalDate =
        day.minus(DatePeriod(days = (day.dayOfWeek.ordinal + 1) % WEEK))

    private companion object {
        const val WEEK = 7
        const val DAYS_TO_MONDAY = 6
    }
}

/** [invoke] takes the week's Monday, as in [WeeklyReport.weekStartDate]. */
class MarkRecapSeenUseCase(private val repository: ICelebrationRepository) : UseCase<String, Unit> {
    override suspend fun invoke(params: String): Try<Unit> = repository.markRecapSeen(params)
}
