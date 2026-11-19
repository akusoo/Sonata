package com.fadhli.sonata.ui.stats

import com.fadhli.sonata.data.stats.StatsRange
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

// All copy is lowercase English, independent of the phone's language and default locale: months and weekdays come
// from the tables below, never from java.time's locale-aware formatters, and numbers are plain digits.

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_HOUR = 3_600_000L

private val MONTH_ABBREVIATIONS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private val WEEKDAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private const val EN_DASH = "–"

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
internal fun formatListenTotal(totalMs: Long): String = when {
    totalMs <= 0L -> "0 min"
    totalMs < MS_PER_MINUTE -> "<1 min"
    totalMs < MS_PER_HOUR -> "${totalMs / MS_PER_MINUTE} min"
    else -> "${totalMs / MS_PER_HOUR} h"
}

/**
 * The masthead line in mono: the period alone ("10-16 Nov 2026"), as on the PStats board.
 *
 * [today] is the local date on the phone; the period always runs up to today (a week or a month that is still
 * going is not shown with days that have not happened yet):
 * - [StatsRange.WEEK]: from the Monday of today's week (Monday to today, Indonesian convention).
 * - [StatsRange.MONTH]: from the 1st of today's month.
 * - [StatsRange.YEAR]: from 1 January of today's year.
 * - [StatsRange.ALL_TIME]: "since <d mon yyyy>" of [firstListen], the local date of the first listen ever. With no
 *   listen at all ([firstListen] null) it reads "all time".
 *
 * Dates are "<day> <mon>" with the day unpadded and the month as its three-letter English abbreviation, and the
 * year once at the end:
 * - same day: "26 oct 2026".
 * - same month: "1–26 oct 2026" (en dash, no spaces).
 * - different months, same year: "1 jan – 26 oct 2026" and "28 sep – 4 oct 2026" (spaces around the dash).
 * - different years: "28 dec 2026 – 2 jan 2027" (both years shown).
 */
internal fun mastheadText(range: StatsRange, today: LocalDate, firstListen: LocalDate?): String {
    val period = when (range) {
        StatsRange.WEEK -> periodText(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today)
        StatsRange.MONTH -> periodText(today.withDayOfMonth(1), today)
        StatsRange.YEAR -> periodText(today.withDayOfYear(1), today)
        StatsRange.ALL_TIME -> firstListen?.let { "since ${dayMonthYear(it)}" } ?: "all time"
    }
    return period
}

private fun dayMonthYear(date: LocalDate): String = "${date.dayOfMonth} ${monthAbbreviation(date)} ${date.year}"

private fun monthAbbreviation(date: LocalDate): String = MONTH_ABBREVIATIONS[date.monthValue - 1]

private fun periodText(start: LocalDate, end: LocalDate): String = when {
    start == end -> dayMonthYear(end)
    start.year != end.year -> "${dayMonthYear(start)} $EN_DASH ${dayMonthYear(end)}"
    start.month != end.month ->
        "${start.dayOfMonth} ${monthAbbreviation(start)} $EN_DASH ${dayMonthYear(end)}"
    else -> "${start.dayOfMonth}$EN_DASH${dayMonthYear(end)}"
}

/**
 * The busiest day's date in words, lowercase: "friday 23 oct" (English weekday, unpadded day, three-letter month).
 * No year.
 */
internal fun busiestDayText(date: LocalDate): String =
    "${WEEKDAY_NAMES[date.dayOfWeek.value - 1]} ${date.dayOfMonth} ${monthAbbreviation(date)}"

/** The plays count in words: "1 play", "14 plays", "0 plays". */
internal fun playsText(count: Int): String = if (count == 1) "1 play" else "$count plays"
