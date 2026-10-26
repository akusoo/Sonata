package com.fadhli.sonata.ui.stats

import com.fadhli.sonata.data.stats.StatsRange
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.util.Locale
import org.junit.Test

/**
 * The stats ("edition") page's text (i59-b): the lead total, the masthead line, the busiest day and the plays count.
 * All pure over explicit values (the "today" and the first listen are passed in, no clock is read), lowercase English
 * whatever the phone's language, so the locale test below pins that against an Indonesian default locale.
 */
class StatsFormatTest {

    private val dash = "–"
    private fun edition(period: String) = "edition · $period"

    // --- formatListenTotal: under an hour whole minutes, from an hour whole hours, both rounded down ---

    @Test
    fun `zero listened time reads zero minutes`() {
        assertThat(formatListenTotal(0L)).isEqualTo("0 min")
    }

    @Test
    fun `a negative total is treated as zero`() {
        assertThat(formatListenTotal(-5_000L)).isEqualTo("0 min")
    }

    @Test
    fun `under one minute reads less than one minute, never zero minutes for a real listen`() {
        assertThat(formatListenTotal(1L)).isEqualTo("<1 min")
        assertThat(formatListenTotal(59_999L)).isEqualTo("<1 min")
    }

    @Test
    fun `from one minute on, whole minutes`() {
        assertThat(formatListenTotal(60_000L)).isEqualTo("1 min")
        assertThat(formatListenTotal(2_700_000L)).isEqualTo("45 min")
    }

    @Test
    fun `under an hour minutes round down, so 59 min 40 s reads 59 min`() {
        assertThat(formatListenTotal(3_580_000L)).isEqualTo("59 min")
    }

    @Test
    fun `an hour exactly reads one hour, and the switch from minutes to hours is at 60 min`() {
        assertThat(formatListenTotal(3_600_000L)).isEqualTo("1 h")
    }

    @Test
    fun `from an hour up whole hours round down, so 1 h 29 min reads 1 h`() {
        assertThat(formatListenTotal(5_340_000L)).isEqualTo("1 h")
        assertThat(formatListenTotal(7_199_999L)).isEqualTo("1 h")
    }

    @Test
    fun `twelve hours reads 12 h`() {
        assertThat(formatListenTotal(43_200_000L)).isEqualTo("12 h")
    }

    @Test
    fun `hundreds of hours read as whole hours`() {
        assertThat(formatListenTotal(312L * 3_600_000L)).isEqualTo("312 h")
        assertThat(formatListenTotal(312L * 3_600_000L + 59L * 60_000L + 59_000L)).isEqualTo("312 h")
    }

    @Test
    fun `thousands of hours are plain digits with no separator`() {
        // A long all-time history can reach four digits of hours; no grouping separator in any locale.
        assertThat(formatListenTotal(1_234L * 3_600_000L)).isEqualTo("1234 h")
    }

    // --- mastheadText: "edition · <period>", the period from its start through today ---

    @Test
    fun `month masthead runs from the 1st through today`() {
        assertThat(mastheadText(StatsRange.MONTH, LocalDate.of(2026, 10, 26), firstListen = null))
            .isEqualTo(edition("1${dash}26 oct 2026"))
    }

    @Test
    fun `month masthead on the 1st is a single date`() {
        assertThat(mastheadText(StatsRange.MONTH, LocalDate.of(2026, 10, 1), firstListen = null))
            .isEqualTo(edition("1 oct 2026"))
    }

    @Test
    fun `week masthead runs from the Monday of today's week through today`() {
        // Friday 23 Oct 2026: the week started Monday 19 Oct.
        assertThat(mastheadText(StatsRange.WEEK, LocalDate.of(2026, 10, 23), firstListen = null))
            .isEqualTo(edition("19${dash}23 oct 2026"))
    }

    @Test
    fun `week masthead on its own Monday is a single date`() {
        // Monday 26 Oct 2026 is the first day of its week.
        assertThat(mastheadText(StatsRange.WEEK, LocalDate.of(2026, 10, 26), firstListen = null))
            .isEqualTo(edition("26 oct 2026"))
    }

    @Test
    fun `week masthead crossing a month boundary names both months`() {
        // Sunday 4 Oct 2026: the week started Monday 28 Sep, so the dash has spaces and both months show.
        assertThat(mastheadText(StatsRange.WEEK, LocalDate.of(2026, 10, 4), firstListen = null))
            .isEqualTo(edition("28 sep $dash 4 oct 2026"))
    }

    @Test
    fun `week masthead crossing a year boundary names both years`() {
        // Saturday 2 Jan 2027: the week started Monday 28 Dec 2026.
        assertThat(mastheadText(StatsRange.WEEK, LocalDate.of(2027, 1, 2), firstListen = null))
            .isEqualTo(edition("28 dec 2026 $dash 2 jan 2027"))
    }

    @Test
    fun `year masthead runs from 1 jan through today, with spaces around the dash`() {
        assertThat(mastheadText(StatsRange.YEAR, LocalDate.of(2026, 10, 26), firstListen = null))
            .isEqualTo(edition("1 jan $dash 26 oct 2026"))
    }

    @Test
    fun `year masthead on 1 jan is a single date in the new year`() {
        assertThat(mastheadText(StatsRange.YEAR, LocalDate.of(2027, 1, 1), firstListen = null))
            .isEqualTo(edition("1 jan 2027"))
    }

    @Test
    fun `all time masthead is since the date of the first listen`() {
        assertThat(mastheadText(StatsRange.ALL_TIME, LocalDate.of(2026, 10, 26), firstListen = LocalDate.of(2024, 3, 5)))
            .isEqualTo(edition("since 5 mar 2024"))
    }

    @Test
    fun `all time masthead with no listen at all reads all time`() {
        assertThat(mastheadText(StatsRange.ALL_TIME, LocalDate.of(2026, 10, 26), firstListen = null))
            .isEqualTo(edition("all time"))
    }

    @Test
    fun `every month has its lowercase English three-letter abbreviation`() {
        val abbreviations = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        abbreviations.forEachIndexed { index, abbr ->
            val today = LocalDate.of(2026, index + 1, 1)
            assertThat(mastheadText(StatsRange.MONTH, today, firstListen = null))
                .isEqualTo(edition("1 $abbr 2026"))
        }
    }

    // --- busiestDayText: "friday 23 oct", no year ---

    @Test
    fun `busiest day reads weekday, unpadded day and month in lowercase words`() {
        assertThat(busiestDayText(LocalDate.of(2026, 10, 23))).isEqualTo("friday 23 oct")
    }

    @Test
    fun `busiest day does not pad a single-digit day`() {
        assertThat(busiestDayText(LocalDate.of(2026, 10, 1))).isEqualTo("thursday 1 oct")
    }

    @Test
    fun `busiest day on a Sunday`() {
        assertThat(busiestDayText(LocalDate.of(2026, 10, 4))).isEqualTo("sunday 4 oct")
    }

    @Test
    fun `busiest day carries no year`() {
        assertThat(busiestDayText(LocalDate.of(2026, 1, 1))).isEqualTo("thursday 1 jan")
    }

    // --- playsText: singular for 1, plural otherwise ---

    @Test
    fun `one play is singular`() {
        assertThat(playsText(1)).isEqualTo("1 play")
    }

    @Test
    fun `zero, two and many plays are plural`() {
        assertThat(playsText(0)).isEqualTo("0 plays")
        assertThat(playsText(2)).isEqualTo("2 plays")
        assertThat(playsText(14)).isEqualTo("14 plays")
    }

    // --- locale: the copy does not follow the phone's language or default locale ---

    @Test
    fun `text stays English lowercase under an Indonesian default locale`() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        try {
            assertThat(mastheadText(StatsRange.MONTH, LocalDate.of(2026, 10, 26), firstListen = null))
                .isEqualTo(edition("1${dash}26 oct 2026"))
            assertThat(busiestDayText(LocalDate.of(2026, 10, 23))).isEqualTo("friday 23 oct")
            assertThat(formatListenTotal(1_234L * 3_600_000L)).isEqualTo("1234 h")
            assertThat(playsText(14)).isEqualTo("14 plays")
        } finally {
            Locale.setDefault(previous)
        }
    }
}
