package utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.datetime.LocalDate

actual fun formatDate(date: LocalDate, style: DateStyle): String {
    val pattern = when (style) {
        DateStyle.DayMonthYear -> "MMM d, y"
        DateStyle.DayMonth -> "MMM d"
        DateStyle.MonthYear -> "MMMM y"
    }
    val calendar = Calendar.getInstance().apply {
        clear()
        set(date.year, date.month.ordinal, date.day)
    }
    return SimpleDateFormat(pattern, Locale.US).format(calendar.time)
}
