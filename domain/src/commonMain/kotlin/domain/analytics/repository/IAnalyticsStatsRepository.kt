package domain.analytics.repository

import core.common.Try
import domain.analytics.model.DailyStudyStats
import domain.analytics.model.MonthlyStats
import domain.analytics.model.ResponseTimeTrend
import domain.analytics.model.StudyHeatmapDay
import domain.analytics.model.StudyInsights
import domain.analytics.model.StudySession
import domain.analytics.model.WeeklyReport
import kotlinx.datetime.LocalDate

interface IAnalyticsStatsRepository {
    suspend fun getStudyInsights(): Try<StudyInsights>
    suspend fun getDailyStats(startDate: String, endDate: String): Try<List<DailyStudyStats>>
    suspend fun getStudyHeatmap(startDate: String, endDate: String): Try<List<StudyHeatmapDay>>
    suspend fun getRecentSessions(limit: Int): Try<List<StudySession>>
    /** The calendar week (Monday to Sunday) that holds [day]. */
    suspend fun getWeeklyReport(day: LocalDate): Try<WeeklyReport>
    suspend fun getMonthlyStats(): Try<List<MonthlyStats>>
    suspend fun getResponseTimeTrend(): Try<List<ResponseTimeTrend>>
    suspend fun syncToBackend(): Try<Int>
}
