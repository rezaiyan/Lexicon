package feature.profile.ui.components

import kotlinx.datetime.LocalDate
import utils.DateStyle
import utils.formatDate

/** Formats an ISO date ("2024-03-15…") as "March 2024" in the app's language; returns the input unchanged if unparseable. */
internal fun formatMemberSince(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size < 2) return isoDate
    val year = parts[0].toIntOrNull() ?: return isoDate
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return isoDate
    return formatDate(LocalDate(year, month, 1), DateStyle.MonthYear)
}
