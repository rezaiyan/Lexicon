package utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.datetime.LocalDate

actual fun formatDate(date: LocalDate, style: DateStyle): String {
    val locale = Locale.getDefault()
    val skeleton = when (style) {
        DateStyle.DayMonthYear -> "yMMMd"
        DateStyle.DayMonth -> "MMMd"
        DateStyle.MonthYear -> "yMMMM"
    }
    // Null only off-device (JVM unit tests, where android.jar is stubbed): fall back to US English.
    val localized: String? = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    val format = if (localized != null) {
        SimpleDateFormat(localized, locale)
    } else {
        val pattern = when (style) {
            DateStyle.DayMonthYear -> "MMM d, y"
            DateStyle.DayMonth -> "MMM d"
            DateStyle.MonthYear -> "MMMM y"
        }
        SimpleDateFormat(pattern, Locale.US)
    }
    val calendar = Calendar.getInstance().apply {
        clear()
        set(date.year, date.month.ordinal, date.day)
    }
    return format.format(calendar.time)
}

actual fun appLanguageTag(): String = Locale.getDefault().toLanguageTag()

internal actual fun languageNameInAppLanguage(code: String): String? {
    val appLocale = Locale.getDefault()
    return Locale(code).getDisplayLanguage(appLocale).replaceFirstChar { it.titlecase(appLocale) }
}
