package data.streak.remote.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data class StreakResponse(
    val currentStreak: Int,
    /** ISO dates; absent on older servers. */
    val coveredDays: List<LocalDate> = emptyList(),
)

@Serializable
data class RecordActivityRequest(
    val count: Int
)

