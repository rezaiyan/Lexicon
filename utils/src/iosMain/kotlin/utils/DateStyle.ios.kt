package utils

import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

actual fun formatDate(date: LocalDate, style: DateStyle): String {
    val components = NSDateComponents().apply {
        year = date.year.toLong()
        month = (date.month.ordinal + 1).toLong()
        day = date.day.toLong()
    }
    val nsDate = NSCalendar.currentCalendar.dateFromComponents(components) ?: return date.toString()
    val formatter = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = "en_US")
        setLocalizedDateFormatFromTemplate(
            when (style) {
                DateStyle.DayMonthYear -> "yMMMd"
                DateStyle.DayMonth -> "MMMd"
                DateStyle.MonthYear -> "yMMMM"
            }
        )
    }
    return formatter.stringFromDate(nsDate)
}
