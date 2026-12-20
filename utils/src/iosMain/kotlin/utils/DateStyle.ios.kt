package utils

import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSLocaleLanguageCode
import platform.Foundation.preferredLanguages

/** The language the app shows (Compose resources follow the same preferred-languages list). */
private fun appLocale(): NSLocale =
    NSLocale(localeIdentifier = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en")

actual fun formatDate(date: LocalDate, style: DateStyle): String {
    val components = NSDateComponents().apply {
        year = date.year.toLong()
        month = (date.month.ordinal + 1).toLong()
        day = date.day.toLong()
    }
    val nsDate = NSCalendar.currentCalendar.dateFromComponents(components) ?: return date.toString()
    val formatter = NSDateFormatter().apply {
        locale = appLocale()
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

actual fun appLanguageTag(): String = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en"

internal actual fun languageNameInAppLanguage(code: String): String? {
    val locale = appLocale()
    return locale.displayNameForKey(NSLocaleLanguageCode, code)
        ?.replaceFirstChar { it.uppercase() }
}
