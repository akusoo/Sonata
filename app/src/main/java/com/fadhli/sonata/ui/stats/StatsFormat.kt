package com.fadhli.sonata.ui.stats

import com.fadhli.sonata.data.stats.StatsRange
import java.time.LocalDate

// CONTRACT STUB (i59-b, tests first). The bodies below are placeholders that return wrong values so the tests fail
// on assertions. The KDoc is the contract the implementation must meet; the implementer may adjust it if the tests
// still hold. All copy is lowercase English, independent of the phone's language and default locale.

/**
 * The total listened time as the lead line of the stats page.
 *
 * - zero or less: "0 min".
 * - under one minute (1 ms to 59 999 ms): "<1 min" (never "0 min" for a range that has listens).
 * - under an hour: whole minutes, rounded down: "45 min", "59 min" for 59 min 40 s.
 * - an hour or more: whole hours, rounded down: "1 h" for 1 h 29 min, "12 h", "312 h".
 *
 * Plain digits, no thousands separator, whatever the locale: 1 234 hours reads "1234 h".
 */
internal fun formatListenTotal(totalMs: Long): String = ""

/**
 * The masthead line in mono: "edition · <period>".
 *
 * [today] is the local date on the phone; the period always runs up to today (a week or a month that is still
 * going is not shown with days that have not happened yet):
 * - [StatsRange.WEEK]: from the Monday of today's week (Monday to today, Indonesian convention).
 * - [StatsRange.MONTH]: from the 1st of today's month.
 * - [StatsRange.YEAR]: from 1 January of today's year.
 * - [StatsRange.ALL_TIME]: "since <d mon yyyy>" of [firstListen], the local date of the first listen ever. With no
 *   listen at all ([firstListen] null) it reads "edition · all time".
 *
 * Dates are "<day> <mon>" with the day unpadded and the month as its three-letter English abbreviation, and the
 * year once at the end:
 * - same day: "26 oct 2026".
 * - same month: "1–26 oct 2026" (en dash, no spaces).
 * - different months, same year: "1 jan – 26 oct 2026" and "28 sep – 4 oct 2026" (spaces around the dash).
 * - different years: "28 dec 2026 – 2 jan 2027" (both years shown).
 */
internal fun mastheadText(range: StatsRange, today: LocalDate, firstListen: LocalDate?): String = ""

/**
 * The busiest day's date in words, lowercase: "friday 23 oct" (English weekday, unpadded day, three-letter month).
 * No year.
 */
internal fun busiestDayText(date: LocalDate): String = ""

/** The plays count in words: "1 play", "14 plays", "0 plays". */
internal fun playsText(count: Int): String = ""
