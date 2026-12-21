package domain.common.util

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import utils.formatDate

/** Epoch millis as a date in the app's language ("Dec 24, 2026", "24. Dez. 2026"). */
object EpochDateFormatter {

    fun toMediumDate(epochMillis: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): String =
        formatDate(Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date)

    fun toShortDate(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        fallback: String = "—",
    ): String = if (epochMillis <= 0L) fallback else toMediumDate(epochMillis, timeZone)
}
