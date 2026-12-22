package fakes

import core.common.Try
import domain.analytics.model.DailyStudyStats
import domain.analytics.model.MonthlyStats
import domain.analytics.model.ResponseTimeTrend
import domain.analytics.model.StudyHeatmapDay
import domain.analytics.model.StudyInsights
import domain.analytics.model.StudySession
import domain.analytics.model.WeeklyReport
import domain.analytics.repository.IAnalyticsStatsRepository
import kotlinx.datetime.LocalDate

/** Answers with [weeklyReport]; the other statistics are empty or fail. */
class FakeAnalyticsStatsRepository(var weeklyReport: Try<WeeklyReport>) : IAnalyticsStatsRepository {
    val requestedDays = mutableListOf<LocalDate>()

    override suspend fun getWeeklyReport(day: LocalDate): Try<WeeklyReport> {
        requestedDays += day
        return weeklyReport
    }

    override suspend fun getStudyInsights(): Try<StudyInsights> = Try.failure(NotImplementedError())
    override suspend fun getDailyStats(startDate: String, endDate: String): Try<List<DailyStudyStats>> =
        Try.success(emptyList())
    override suspend fun getStudyHeatmap(startDate: String, endDate: String): Try<List<StudyHeatmapDay>> =
        Try.success(emptyList())
    override suspend fun getRecentSessions(limit: Int): Try<List<StudySession>> = Try.success(emptyList())
    override suspend fun getMonthlyStats(): Try<List<MonthlyStats>> = Try.success(emptyList())
    override suspend fun getResponseTimeTrend(): Try<List<ResponseTimeTrend>> = Try.success(emptyList())
    override suspend fun syncToBackend(): Try<Int> = Try.success(0)
}
