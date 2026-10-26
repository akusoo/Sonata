package com.fadhli.sonata.data.stats

import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.model.Track
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * CONTRACT STUBS (i59-a, tests first). Every function here returns a deliberately wrong value so the
 * tests in app/src/test/.../data/stats fail on assertions. The real bodies are the implementer's; the
 * signatures and the KDoc are the contract and may be adjusted only if the tests still hold.
 */

/** The four ranges of the statistics page. Calendar ranges in the phone's zone, see [rangeStart]. */
enum class StatsRange { WEEK, MONTH, YEAR, ALL_TIME }

/**
 * Lower bound of [range] as seen from [zone] at [now]: Monday 00:00 for [StatsRange.WEEK] (Indonesian
 * convention, so a Sunday belongs to the week that started six days earlier), the 1st at 00:00 for
 * [StatsRange.MONTH], 1 January at 00:00 for [StatsRange.YEAR]. `null` for [StatsRange.ALL_TIME].
 *
 * STUB: always returns [Instant.EPOCH].
 */
fun rangeStart(range: StatsRange, now: Instant, zone: ZoneId): Instant? = Instant.EPOCH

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
 *
 * STUB: always returns a Loaded with sentinel values (-1 counts), so every assertion fails.
 */
fun computeStats(
    listens: List<ListenEntity>,
    tracksById: Map<Long, Track>,
    range: StatsRange,
    now: Instant,
    zone: ZoneId,
): StatsResult = StatsResult.Loaded(
    listenCount = -1,
    totalMs = -1L,
    topTracks = emptyList(),
    topArtists = emptyList(),
    topAlbums = emptyList(),
    busiestDay = BusiestDay(LocalDate.MIN, 0L, 0),
)
