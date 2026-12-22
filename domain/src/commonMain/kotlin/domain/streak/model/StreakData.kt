package domain.streak.model

import kotlinx.datetime.LocalDate

/** @param coveredDays missed days the streak survived (one in seven is covered), newest first. */
data class StreakData(val currentStreak: Int, val coveredDays: List<LocalDate> = emptyList())
