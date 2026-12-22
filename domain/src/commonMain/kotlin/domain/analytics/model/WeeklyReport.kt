package domain.analytics.model

import kotlinx.datetime.LocalDate

data class WeeklyReport(
    val cardsReviewed: Int,
    val previousWeekCardsReviewed: Int,
    val changePercent: Double?,
    val accuracyPercent: Double,
    val wordsMastered: Int,
    val totalStudyTimeMs: Long,
    val sessionsCount: Int,
    val bestDay: BestDay?,
    val weekStartDate: String,
    val weekEndDate: String,
    /** A few of the words that became known, newest first. */
    val knownWords: List<String> = emptyList(),
    /** The most often missed word among those that moved up. */
    val hardestWordBeaten: BeatenWord? = null,
)

data class BeatenWord(val word: String, val translation: String, val misses: Int)

data class BestDay(
    val dayName: String,
    val cardsReviewed: Int,
    val accuracyPercent: Double,
    val date: LocalDate? = null,
)
