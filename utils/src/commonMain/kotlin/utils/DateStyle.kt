package utils

import kotlinx.datetime.LocalDate

/** How much of a date to show; each platform orders and spells it in English. */
enum class DateStyle {
    /** "Dec 24, 2026". */
    DayMonthYear,

    /** "Dec 24". */
    DayMonth,

    /** "August 2026". */
    MonthYear,
}

/**
 * The app is in English only, whatever the phone's language. Sent as Accept-Language too, so pushes and
 * insights written by the server match. The languages a learner picks are for their words, not for the app.
 */
const val APP_LANGUAGE = "en"

/** [date] written in English. */
expect fun formatDate(date: LocalDate, style: DateStyle = DateStyle.DayMonthYear): String
