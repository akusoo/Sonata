package com.fadhli.sonata.data.onthisday

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

/**
 * [onThisDayWindows] is the date math behind the "on this day" strip, and it is pure, so these run on plain
 * dates. Ranges are CLOSED epoch-millis `LongRange`s: `first` is the local start of the first day and `last` is
 * the last millisecond of the last day. The expected values use [dayRange], which is the same definition written
 * from the day list, so a listen at `last` is inside and `last + 1` is outside.
 *
 * Pinned rules: one window per earlier year, oldest first; the current year never gets a window and a window of
 * the last year is cut at the end of last year; 29 February maps to 28 February in non-leap years; the year of
 * `earliest` is read in the zone; null or a current-year `earliest` gives nothing.
 */
class OnThisDayWindowsTest {

    // --- the normal case and the year range ---

    @Test
    fun `a normal date gives the same month and day in the one earlier year, plus and minus 3 days`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2025, 1, 1),
        )

        assertThat(windows).containsExactly(dayRange(LocalDate.of(2025, 10, 24), LocalDate.of(2025, 10, 30), JAKARTA))
    }

    @Test
    fun `one window per earlier year, oldest year first, starting from the year of the earliest listen`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2024, 5, 1),
        )

        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2024, 10, 24), LocalDate.of(2024, 10, 30), JAKARTA),
            dayRange(LocalDate.of(2025, 10, 24), LocalDate.of(2025, 10, 30), JAKARTA),
        ).inOrder()
    }

    @Test
    fun `an earliest listen three years back gives three windows`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2023, 6, 1),
        )

        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2023, 10, 24), LocalDate.of(2023, 10, 30), JAKARTA),
            dayRange(LocalDate.of(2024, 10, 24), LocalDate.of(2024, 10, 30), JAKARTA),
            dayRange(LocalDate.of(2025, 10, 24), LocalDate.of(2025, 10, 30), JAKARTA),
        ).inOrder()
    }

    @Test
    fun `an earliest listen in last year gives exactly last year's window`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2025, 12, 1),
        )

        assertThat(windows).containsExactly(dayRange(LocalDate.of(2025, 10, 24), LocalDate.of(2025, 10, 30), JAKARTA))
    }

    @Test
    fun `an earliest listen in the current year gives no windows`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2026, 1, 5),
        )

        assertThat(windows).isEmpty()
    }

    @Test
    fun `an earliest listen after today gives no windows`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2027, 2, 1),
        )

        assertThat(windows).isEmpty()
    }

    @Test
    fun `a null earliest listen gives no windows`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = null,
        )

        assertThat(windows).isEmpty()
    }

    @Test
    fun `the year of the earliest listen is read in the zone, not in UTC`() {
        // 31 December 2025 18:00 UTC is already 1 January 2026 01:00 in Jakarta: the current year, so no windows.
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = Instant.parse("2025-12-31T18:00:00Z"),
        )

        assertThat(windows).isEmpty()
    }

    // --- New Year and the end of the last year ---

    @Test
    fun `today 1 January gives windows that run from 29 December into 4 January of each earlier year`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2027, 1, 1),
            zone = JAKARTA,
            earliest = instantAt(2025, 6, 1),
        )

        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2024, 12, 29), LocalDate.of(2025, 1, 4), JAKARTA),
            dayRange(LocalDate.of(2025, 12, 29), LocalDate.of(2026, 1, 4), JAKARTA),
        ).inOrder()
    }

    @Test
    fun `today 30 December cuts last year's window at the end of last year, so it never reaches this year`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 12, 30),
            zone = JAKARTA,
            earliest = instantAt(2025, 6, 1),
        )

        // The unclipped window would run to 2 January 2026, into the current year.
        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2025, 12, 27), LocalDate.of(2025, 12, 31), JAKARTA),
        )
    }

    @Test
    fun `today 30 December keeps an earlier year's window that runs into the next, earlier, year`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 12, 30),
            zone = JAKARTA,
            earliest = instantAt(2024, 1, 1),
        )

        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2024, 12, 27), LocalDate.of(2025, 1, 2), JAKARTA),
            dayRange(LocalDate.of(2025, 12, 27), LocalDate.of(2025, 12, 31), JAKARTA),
        ).inOrder()
    }

    // --- 29 February ---

    @Test
    fun `29 February today anchors on 28 February in non-leap years and on 29 February in leap years`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2028, 2, 29),
            zone = JAKARTA,
            earliest = instantAt(2024, 1, 1),
        )

        assertThat(windows).containsExactly(
            dayRange(LocalDate.of(2024, 2, 26), LocalDate.of(2024, 3, 3), JAKARTA), // 2024 is leap: 29 February
            dayRange(LocalDate.of(2025, 2, 25), LocalDate.of(2025, 3, 3), JAKARTA), // 28 February
            dayRange(LocalDate.of(2026, 2, 25), LocalDate.of(2026, 3, 3), JAKARTA), // 28 February
            dayRange(LocalDate.of(2027, 2, 25), LocalDate.of(2027, 3, 3), JAKARTA), // 28 February
        ).inOrder()
    }

    // --- zones and bounds ---

    @Test
    fun `in Asia Jakarta the window starts at local midnight and ends at the last millisecond of the local end day`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2025, 1, 1),
        )

        // 24 October 00:00 at UTC+7 is 23 October 17:00 UTC; 30 October 23:59:59.999 at UTC+7 is 30 October 16:59:59.999 UTC.
        assertThat(windows).containsExactly(
            LongRange(
                Instant.parse("2025-10-23T17:00:00Z").toEpochMilli(),
                Instant.parse("2025-10-30T16:59:59.999Z").toEpochMilli(),
            ),
        )
    }

    @Test
    fun `a window that spans a daylight-saving change still starts and ends on local days`() {
        // 9 March 2025 is a 23-hour day in New York, so the 7-day window is 167 hours minus 1 ms long.
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 3, 10),
            zone = NEW_YORK,
            earliest = Instant.parse("2025-01-01T05:00:00Z"),
        )

        assertThat(windows).containsExactly(dayRange(LocalDate.of(2025, 3, 7), LocalDate.of(2025, 3, 13), NEW_YORK))
        val window = windows.single()
        assertThat(window.last - window.first).isEqualTo(167L * 60 * 60 * 1000 - 1)
    }

    // --- radius ---

    @Test
    fun `the default radius is 3 days`() {
        assertThat(ON_THIS_DAY_RADIUS_DAYS).isEqualTo(3)
    }

    @Test
    fun `a radius of 0 gives only the same calendar day`() {
        val windows = onThisDayWindows(
            today = LocalDate.of(2026, 10, 27),
            zone = JAKARTA,
            earliest = instantAt(2025, 1, 1),
            radiusDays = 0,
        )

        assertThat(windows).containsExactly(dayRange(LocalDate.of(2025, 10, 27), LocalDate.of(2025, 10, 27), JAKARTA))
    }

    // --- fixtures ---

    /** The closed range from the local start of [first] to the last millisecond of [last], in [zone]. */
    private fun dayRange(first: LocalDate, last: LocalDate, zone: ZoneId): LongRange =
        LongRange(
            first.atStartOfDay(zone).toInstant().toEpochMilli(),
            last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1,
        )

    private fun instantAt(year: Int, month: Int, day: Int): Instant =
        LocalDate.of(year, month, day).atStartOfDay(JAKARTA).toInstant()

    private companion object {
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
