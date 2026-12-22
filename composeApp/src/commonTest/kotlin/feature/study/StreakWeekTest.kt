package feature.study

import feature.study.ui.study.StreakDay
import feature.study.ui.study.streakWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class StreakWeekTest {

    private val today = LocalDate(2026, 12, 20)

    /** S studied, C covered, . open; oldest first, today last. */
    private fun week(streak: Int, vararg covered: Int, doneToday: Boolean): String =
        streakWeek(streak, covered.map { LocalDate(2026, 12, it) }, doneToday, today).joinToString("") {
            when (it) {
                StreakDay.Studied -> "S"
                StreakDay.Covered -> "C"
                StreakDay.Open -> "."
            }
        }

    @Test
    fun `a covered day sits between the studied ones and takes nothing off the count`() {
        assertEquals("..SSCSS", week(4, 18, doneToday = true))
        assertEquals(".SSSSC.", week(4, 19, doneToday = false))
    }

    @Test
    fun `without a covered day the strip fills back from the last studied day`() {
        assertEquals("....SSS", week(3, doneToday = true))
        assertEquals("...SSS.", week(3, doneToday = false))
        assertEquals("SSSSSSS", week(30, doneToday = true))
        assertEquals(".......", week(0, doneToday = false))
    }

    @Test
    fun `a day covered before the streak shown is not marked`() {
        assertEquals("....SSS", week(3, 17, doneToday = true))
    }
}
