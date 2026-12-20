package utils

import kotlinx.datetime.LocalDate

@Suppress("UnusedParameter") // read by the js() body
private fun intlDate(
    year: Int,
    month: Int,
    day: Int,
    withYear: Boolean,
    withDay: Boolean,
    longMonth: Boolean,
): String =
    js(
        """new Intl.DateTimeFormat(undefined, {
            year: withYear ? 'numeric' : undefined,
            month: longMonth ? 'long' : 'short',
            day: withDay ? 'numeric' : undefined
        }).format(new Date(year, month - 1, day))"""
    )

@Suppress("UnusedParameter") // read by the js() body
private fun intlLanguageName(code: String): String? =
    js(
        """(typeof Intl.DisplayNames === 'function')
            ? (new Intl.DisplayNames(undefined, { type: 'language' }).of(code) || null)
            : null"""
    )

actual fun appLanguageTag(): String = navigatorLanguage()

private fun navigatorLanguage(): String = js("navigator.language || 'en'")

actual fun formatDate(date: LocalDate, style: DateStyle): String = intlDate(
    year = date.year,
    month = date.month.ordinal + 1,
    day = date.day,
    withYear = style != DateStyle.DayMonth,
    withDay = style != DateStyle.MonthYear,
    longMonth = style == DateStyle.MonthYear,
)

internal actual fun languageNameInAppLanguage(code: String): String? =
    intlLanguageName(code)?.replaceFirstChar { it.uppercase() }
