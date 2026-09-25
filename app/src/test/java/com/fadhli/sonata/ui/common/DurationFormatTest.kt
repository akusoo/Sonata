package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests the duration formatting functions: [formatMinutesSeconds] and [formatHoursMinutes].
 */
class DurationFormatTest {

    // ====== formatMinutesSeconds ======

    @Test
    fun `formatMinutesSeconds formats zero as 0m 0s`() {
        val result = formatMinutesSeconds(0)
        assertThat(result).isEqualTo("0m 0s")
    }

    @Test
    fun `formatMinutesSeconds formats seconds only`() {
        val result = formatMinutesSeconds(45_000)
        assertThat(result).isEqualTo("0m 45s")
    }

    @Test
    fun `formatMinutesSeconds floors to whole seconds`() {
        val result = formatMinutesSeconds(45_999)
        assertThat(result).isEqualTo("0m 45s")
    }

    @Test
    fun `formatMinutesSeconds formats minutes and seconds`() {
        val result = formatMinutesSeconds(2_530_000)
        assertThat(result).isEqualTo("42m 10s")
    }

    @Test
    fun `formatMinutesSeconds allows minutes beyond 60`() {
        val result = formatMinutesSeconds(4_530_000)
        assertThat(result).isEqualTo("75m 30s")
    }

    @Test
    fun `formatMinutesSeconds clamps negative to 0m 0s`() {
        val result = formatMinutesSeconds(-1000)
        assertThat(result).isEqualTo("0m 0s")
    }

    @Test
    fun `formatMinutesSeconds edge case 59 seconds`() {
        val result = formatMinutesSeconds(59_999)
        assertThat(result).isEqualTo("0m 59s")
    }

    @Test
    fun `formatMinutesSeconds large duration`() {
        val result = formatMinutesSeconds(600_000)
        assertThat(result).isEqualTo("10m 0s")
    }

    // ====== formatHoursMinutes ======

    @Test
    fun `formatHoursMinutes formats zero as 0m`() {
        val result = formatHoursMinutes(0)
        assertThat(result).isEqualTo("0m")
    }

    @Test
    fun `formatHoursMinutes formats seconds only as 0m`() {
        val result = formatHoursMinutes(59_999)
        assertThat(result).isEqualTo("0m")
    }

    @Test
    fun `formatHoursMinutes formats minutes under 1 hour`() {
        val result = formatHoursMinutes(2_520_000)
        assertThat(result).isEqualTo("42m")
    }

    @Test
    fun `formatHoursMinutes formats exactly 1 hour as 1h 0m`() {
        val result = formatHoursMinutes(3_600_000)
        assertThat(result).isEqualTo("1h 0m")
    }

    @Test
    fun `formatHoursMinutes formats hours and minutes`() {
        val result = formatHoursMinutes(11_520_000)
        assertThat(result).isEqualTo("3h 12m")
    }

    @Test
    fun `formatHoursMinutes just under 1 hour`() {
        // 3_599_999 ms is 59 min 59.999 s: still under an hour, so minutes only, floored.
        val result = formatHoursMinutes(3_599_999)
        assertThat(result).isEqualTo("59m")
    }

    @Test
    fun `formatHoursMinutes clamps negative to 0m`() {
        val result = formatHoursMinutes(-1000)
        assertThat(result).isEqualTo("0m")
    }

    @Test
    fun `formatHoursMinutes large duration multiple hours`() {
        val result = formatHoursMinutes(36_000_000)
        assertThat(result).isEqualTo("10h 0m")
    }

    @Test
    fun `formatHoursMinutes floors to whole minutes`() {
        val result = formatHoursMinutes(11_520_500)
        assertThat(result).isEqualTo("3h 12m")
    }
}
