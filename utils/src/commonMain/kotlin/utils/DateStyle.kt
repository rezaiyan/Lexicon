package utils

import kotlinx.datetime.LocalDate

/** How much of a date to show; each platform orders and spells it for the app's language. */
enum class DateStyle {
    /** "Dec 24, 2026", "24. Dez. 2026". */
    DayMonthYear,

    /** "Dec 24", "24. Dez.". */
    DayMonth,

    /** "August 2026". */
    MonthYear,
}

/** [date] written the way the app's current language writes dates. */
expect fun formatDate(date: LocalDate, style: DateStyle = DateStyle.DayMonthYear): String

/** The app's current language as a BCP 47 tag ("de-DE"), for the server's Accept-Language. */
expect fun appLanguageTag(): String

/** The name of the language with ISO code [code] in the app's current language, or null if unknown. */
internal expect fun languageNameInAppLanguage(code: String): String?

/** This language's name in the app's language ("Deutsch" → "German" for an English UI, "Englisch" for a German one). */
val Language.localizedName: String
    get() = languageNameInAppLanguage(code)?.takeIf { it.isNotBlank() && it != code } ?: displayName
