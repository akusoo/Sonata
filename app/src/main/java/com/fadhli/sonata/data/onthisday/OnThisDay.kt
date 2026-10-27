package com.fadhli.sonata.data.onthisday

import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.model.Track
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** How many tracks the "on this day" strip shows (issue #57). */
internal const val ON_THIS_DAY_LIMIT = 10

/** Days either side of today's month and day that still count as "that day". */
internal const val ON_THIS_DAY_RADIUS_DAYS = 3

/**
 * One window per earlier year, oldest year first: the same month and day as [today] in that year (29 February
 * maps to 28 February in a non-leap year), plus and minus [radiusDays] days.
 *
 * Ranges are CLOSED, as `LongRange` always is, in epoch millis: `first` is the local start of the window's first
 * day in [zone], and `last` is the last millisecond of its last day (the start of the next day minus 1). A listen
 * at exactly `last` is inside the window; one at `last + 1` is outside.
 *
 * Years: from the year of [earliest] (read in [zone]) up to `today.year - 1`. The current year never gets a
 * window. A window of the last year is cut at the last millisecond of `today.year - 1`, so it never reaches into
 * the current year, even when its days run past New Year's Day (today 30 December).
 * Returns an empty list when [earliest] is null, or when it is not before `today.year`.
 */
internal fun onThisDayWindows(
    today: LocalDate,
    zone: ZoneId,
    earliest: Instant?,
    radiusDays: Int = ON_THIS_DAY_RADIUS_DAYS,
): List<LongRange> {
    if (earliest == null) return emptyList()
    val firstYear = earliest.atZone(zone).year
    val lastYear = today.year - 1
    // The first day of the current year: nothing at or after it may be inside a window.
    val currentYearStart = LocalDate.of(today.year, 1, 1)
    return (firstYear..lastYear).map { year ->
        // withYear moves 29 February to 28 February in a non-leap year.
        val anchor = today.withYear(year)
        val firstDay = anchor.minusDays(radiusDays.toLong())
        val endExclusive = minOf(anchor.plusDays(radiusDays.toLong() + 1), currentYearStart)
        LongRange(
            firstDay.atStartOfDay(zone).toInstant().toEpochMilli(),
            endExclusive.atStartOfDay(zone).toInstant().toEpochMilli() - 1,
        )
    }
}

/**
 * [listens] are listened plays already inside the windows (the DAO applies the listened rule and the range).
 * The result is the distinct tracks, ordered by number of listens (most first), ties by the most recent listen
 * of each track (most recent first), then by track id so the order is stable. A track missing from [tracksById]
 * is skipped, and the [limit] applies after skipping, so a deleted file never costs a slot. Empty input gives an
 * empty list.
 */
internal fun selectOnThisDay(
    listens: List<ListenEntity>,
    tracksById: Map<Long, Track>,
    limit: Int = ON_THIS_DAY_LIMIT,
): List<Track> {
    class Tally(var count: Int = 0, var latest: Long = Long.MIN_VALUE)

    val tallies = HashMap<Long, Tally>()
    for (listen in listens) {
        if (listen.trackId !in tracksById) continue
        val tally = tallies.getOrPut(listen.trackId) { Tally() }
        tally.count++
        if (listen.startedAt > tally.latest) tally.latest = listen.startedAt
    }
    return tallies.entries
        .sortedWith(
            compareByDescending<Map.Entry<Long, Tally>> { it.value.count }
                .thenByDescending { it.value.latest }
                .thenBy { it.key },
        )
        .take(limit)
        .mapNotNull { tracksById[it.key] }
}
