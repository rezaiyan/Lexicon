package domain.common.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import utils.formatDate
import kotlin.test.Test
import kotlin.test.assertEquals

// The spelling ("Jan 15, 2025", "15 Jan 2025", "15. Jan. 2025") follows the runner's locale, so these
// check which calendar day the epoch lands on; formatDate owns the wording.
class EpochDateFormatterTest {

    // 2025-01-15 12:00:00 UTC
    private val jan15 = 1736942400000L

    // 2025-12-31 00:00:00 UTC
    private val dec31 = 1767139200000L

    @Test
    fun `toMediumDate formats the UTC day of the timestamp`() {
        assertEquals(formatDate(LocalDate(2025, 1, 15)), EpochDateFormatter.toMediumDate(jan15, TimeZone.UTC))
        assertEquals(formatDate(LocalDate(2025, 12, 31)), EpochDateFormatter.toMediumDate(dec31, TimeZone.UTC))
    }

    @Test
    fun `toMediumDate uses the given time zone`() {
        // Midnight UTC on Dec 31 is still Dec 30 five hours west (a fixed offset: wasm has no zone database).
        val utcMinus5 = UtcOffset(hours = -5).asTimeZone()
        assertEquals(formatDate(LocalDate(2025, 12, 30)), EpochDateFormatter.toMediumDate(dec31, utcMinus5))
    }

    @Test
    fun `toShortDate shows the fallback for a missing date`() {
        assertEquals("—", EpochDateFormatter.toShortDate(0L))
    }
}
