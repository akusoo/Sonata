package com.fadhli.sonata.data.stats

import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.library.syntheticArtistId
import com.fadhli.sonata.data.model.Track
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** The four ranges of the statistics page. Calendar ranges in the phone's zone, see [rangeStart]. */
enum class StatsRange { WEEK, MONTH, YEAR, ALL_TIME }

/**
 * Lower bound of [range] as seen from [zone] at [now]: Monday 00:00 for [StatsRange.WEEK] (Indonesian
 * convention, so a Sunday belongs to the week that started six days earlier), the 1st at 00:00 for
 * [StatsRange.MONTH], 1 January at 00:00 for [StatsRange.YEAR]. `null` for [StatsRange.ALL_TIME].
 */
fun rangeStart(range: StatsRange, now: Instant, zone: ZoneId): Instant? {
    val today = now.atZone(zone).toLocalDate()
    val firstDay = when (range) {
        StatsRange.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        StatsRange.MONTH -> today.withDayOfMonth(1)
        StatsRange.YEAR -> today.withDayOfYear(1)
        StatsRange.ALL_TIME -> return null
    }
    return firstDay.atStartOfDay(zone).toInstant()
}

/**
 * A row of the top-tracks list. [trackId] is the MediaStore id; [artist] is the track's display artist
 * string as tagged ("A & B").
 */
data class TopTrack(
    val trackId: Long,
    val title: String,
    val artist: String,
    val listenCount: Int,
    val listenedMs: Long,
)

/**
 * A row of the top-artists list. [artistId] is `syntheticArtistId(name)`, the same id the Artists tab
 * uses; [name] is the first spelling met.
 */
data class TopArtist(
    val artistId: Long,
    val name: String,
    val listenCount: Int,
    val listenedMs: Long,
)

/**
 * A row of the top-albums list, grouped by [albumId] (not by title). [artist] is the album's artist as the
 * Albums tab shows it.
 */
data class TopAlbum(
    val albumId: Long,
    val title: String,
    val artist: String,
    val listenCount: Int,
    val listenedMs: Long,
)

/** The local date (in the phone's zone) with the most listened time in the range, and what it held. */
data class BusiestDay(
    val date: LocalDate,
    val listenedMs: Long,
    val listenCount: Int,
)

/**
 * What the statistics page shows for one range.
 *
 * - [Empty]: no counted listens in the range (none at all, or every one is for a track no longer in the
 *   library).
 * - [Loaded]: at least one counted listen. Each top list holds at most five rows, fewer when fewer exist.
 *   [totalMs] is the sum of `listenedMs` (real playing time, not track length).
 */
sealed interface StatsResult {

    data object Empty : StatsResult

    data class Loaded(
        val listenCount: Int,
        val totalMs: Long,
        val topTracks: List<TopTrack>,
        val topArtists: List<TopArtist>,
        val topAlbums: List<TopAlbum>,
        val busiestDay: BusiestDay,
        /** The local date of the earliest counted listen in the range (the masthead's "since ..." for all time). */
        val firstListen: LocalDate,
    ) : StatsResult
}

/**
 * Pure statistics over already-loaded inputs. [listens] are the LISTENED plays (the DAO applies the
 * threshold; skips never reach here). [tracksById] is the filtered library (`MediaLibraryRepository.tracks()`).
 *
 * A "counted" listen has `startedAt` at or after [rangeStart] of [range] (no lower bound for ALL_TIME),
 * at or before [now], and a track id present in [tracksById]. Only counted listens feed every number.
 *
 * Ranking (top tracks, artists and albums, by number of counted listens, then):
 *  1. more listened time (`listenedMs` sum) first,
 *  2. the most recent counted listen first,
 *  3. name, case-insensitive,
 *  4. id, lower first.
 * Artists credit each name in `Track.artists` once per listen. Albums group by `albumId`.
 *
 * Busiest day: the local date with the most listened time, ties going to the most recent date.
 */
fun computeStats(
    listens: List<ListenEntity>,
    tracksById: Map<Long, Track>,
    range: StatsRange,
    now: Instant,
    zone: ZoneId,
): StatsResult {
    val fromMillis = rangeStart(range, now, zone)?.toEpochMilli() ?: Long.MIN_VALUE
    val nowMillis = now.toEpochMilli()

    var listenCount = 0
    var totalMs = 0L
    var firstListenAt = Long.MAX_VALUE
    val perTrack = LinkedHashMap<Long, Tally>()
    val perDay = HashMap<LocalDate, DayTally>()

    // The one pass over the listens: no lookups beyond the in-memory library map.
    for (listen in listens) {
        if (listen.startedAt < fromMillis || listen.startedAt > nowMillis) continue
        val track = tracksById[listen.trackId] ?: continue
        listenCount++
        totalMs += listen.listenedMs
        if (listen.startedAt < firstListenAt) firstListenAt = listen.startedAt
        perTrack.getOrPut(track.id) { Tally(track) }.add(listen.listenedMs, listen.startedAt)
        val date = Instant.ofEpochMilli(listen.startedAt).atZone(zone).toLocalDate()
        perDay.getOrPut(date) { DayTally() }.add(listen.listenedMs)
    }
    if (listenCount == 0) return StatsResult.Empty

    // Artists and albums are folded from the per-track tallies (at most one entry per library track).
    val perArtist = HashMap<Long, GroupTally>()
    val perAlbum = HashMap<Long, GroupTally>()
    val creditedNow = HashSet<Long>()
    for (tally in perTrack.values) {
        val track = tally.track
        creditedNow.clear()
        for (name in track.artists) {
            val artistId = syntheticArtistId(name)
            if (creditedNow.add(artistId)) {
                perArtist.getOrPut(artistId) { GroupTally(artistId, name, track.artist) }.merge(tally)
            }
        }
        perAlbum.getOrPut(track.albumId) { GroupTally(track.albumId, track.album, track.artist) }.merge(tally)
    }

    val busiest = perDay.entries.maxWith(
        compareBy<Map.Entry<LocalDate, DayTally>> { it.value.listenedMs }.thenBy { it.key },
    )

    return StatsResult.Loaded(
        listenCount = listenCount,
        totalMs = totalMs,
        topTracks = perTrack.values
            .sortedWith(RANKING.thenBy(String.CASE_INSENSITIVE_ORDER) { it.track.title }.thenBy { it.track.id })
            .take(TOP_COUNT)
            .map { TopTrack(it.track.id, it.track.title, it.track.artist, it.count, it.listenedMs) },
        topArtists = perArtist.values
            .sortedWith(GROUP_RANKING)
            .take(TOP_COUNT)
            .map { TopArtist(it.id, it.name, it.count, it.listenedMs) },
        topAlbums = perAlbum.values
            .sortedWith(GROUP_RANKING)
            .take(TOP_COUNT)
            .map { TopAlbum(it.id, it.name, it.secondary, it.count, it.listenedMs) },
        busiestDay = BusiestDay(busiest.key, busiest.value.listenedMs, busiest.value.listenCount),
        firstListen = Instant.ofEpochMilli(firstListenAt).atZone(zone).toLocalDate(),
    )
}

private const val TOP_COUNT = 5

/** Running totals of one track's counted listens. */
private class Tally(val track: Track) {
    var count = 0
    var listenedMs = 0L
    var latest = Long.MIN_VALUE

    fun add(ms: Long, startedAt: Long) {
        count++
        listenedMs += ms
        if (startedAt > latest) latest = startedAt
    }
}

/** Running totals of one artist or album: the sum of its tracks' [Tally]s. [name] is the first spelling met. */
private class GroupTally(val id: Long, val name: String, val secondary: String) {
    var count = 0
    var listenedMs = 0L
    var latest = Long.MIN_VALUE

    fun merge(tally: Tally) {
        count += tally.count
        listenedMs += tally.listenedMs
        if (tally.latest > latest) latest = tally.latest
    }
}

private class DayTally {
    var listenedMs = 0L
    var listenCount = 0

    fun add(ms: Long) {
        listenedMs += ms
        listenCount++
    }
}

/** Shared head of the ranking chain: listens, then listened time, then the most recent listen (all descending). */
private val RANKING: Comparator<Tally> =
    compareByDescending<Tally> { it.count }.thenByDescending { it.listenedMs }.thenByDescending { it.latest }

private val GROUP_RANKING: Comparator<GroupTally> =
    compareByDescending<GroupTally> { it.count }
        .thenByDescending { it.listenedMs }
        .thenByDescending { it.latest }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        .thenBy { it.id }
