package com.fadhli.sonata.data.stats

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

/**
 * [rangeStart]: calendar ranges in the phone's zone. Fixture dates: Monday 26 October 2026 is a Monday
 * (checked), Sunday 1 November 2026 a Sunday, Wednesday 28 October 2026 is mid-week. Jakarta (UTC+7) is
 * the zone under test, so an instant can be one date in UTC and the next in Jakarta.
 */
class ListeningStatsRangeTest {

    @Test
    fun `week starts on Monday 00 00 when today is Monday`() {
        val now = jakarta(2026, 10, 26, 9, 30)

        assertThat(rangeStart(StatsRange.WEEK, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 26))
    }

    @Test
    fun `the first minute of Monday already belongs to that Monday's week`() {
        val now = jakarta(2026, 10, 26, 0, 1)

        assertThat(rangeStart(StatsRange.WEEK, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 26))
    }

    @Test
    fun `week on a Sunday starts on the Monday six days earlier`() {
        val now = jakarta(2026, 11, 1, 23, 59)

        assertThat(rangeStart(StatsRange.WEEK, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 26))
    }

    @Test
    fun `week mid-week starts on this week's Monday`() {
        val now = jakarta(2026, 10, 28, 15, 0)

        assertThat(rangeStart(StatsRange.WEEK, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 26))
    }

    @Test
    fun `month starts on the 1st at 00 00`() {
        val now = jakarta(2026, 10, 28, 15, 0)

        assertThat(rangeStart(StatsRange.MONTH, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 1))
    }

    @Test
    fun `year starts on 1 January at 00 00`() {
        val now = jakarta(2026, 10, 28, 15, 0)

        assertThat(rangeStart(StatsRange.YEAR, now, JAKARTA)).isEqualTo(jakarta(2026, 1, 1))
    }

    @Test
    fun `all time has no start`() {
        val now = jakarta(2026, 10, 28, 15, 0)

        assertThat(rangeStart(StatsRange.ALL_TIME, now, JAKARTA)).isNull()
    }

    @Test
    fun `week is cut on the phone zone date, not the UTC date`() {
        // Monday 26 01:00 in Jakarta, still Sunday 25 in UTC: the week is the one starting Monday 26.
        val now = Instant.parse("2026-10-25T18:00:00Z")

        assertThat(rangeStart(StatsRange.WEEK, now, JAKARTA)).isEqualTo(jakarta(2026, 10, 26))
    }

    @Test
    fun `month is cut on the phone zone date, not the UTC date`() {
        // 1 November 01:00 in Jakarta, still 31 October in UTC: the month is November.
        val now = Instant.parse("2026-10-31T18:00:00Z")

        assertThat(rangeStart(StatsRange.MONTH, now, JAKARTA)).isEqualTo(jakarta(2026, 11, 1))
    }

    @Test
    fun `year is cut on the phone zone date, not the UTC date`() {
        // 1 January 2027 02:00 in Jakarta, still 31 December 2026 in UTC: the year is 2027.
        val now = Instant.parse("2026-12-31T19:00:00Z")

        assertThat(rangeStart(StatsRange.YEAR, now, JAKARTA)).isEqualTo(jakarta(2027, 1, 1))
    }

    private companion object {
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")

        fun jakarta(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Instant =
            ZonedDateTime.of(year, month, day, hour, minute, 0, 0, JAKARTA).toInstant()
    }
}
