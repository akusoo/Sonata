package com.fadhli.sonata.data.collections

import com.fadhli.sonata.data.model.Track

/** How many tracks the "recently added" collection page holds: the newest 100. */
internal const val RECENTLY_ADDED_LIMIT = 100

/** Newest [Track.dateAddedSeconds] first, ties by title (case-insensitive), then by id so the order is stable. */
private val NEWEST_FIRST: Comparator<Track> =
    compareByDescending<Track> { it.dateAddedSeconds }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        .thenBy { it.id }

/**
 * The tracks for the "recently added" collection: newest [Track.dateAddedSeconds] first, ties by title
 * (case-insensitive), then by id so the order is stable, at most [limit]. Empty in, empty out.
 */
internal fun selectRecentlyAdded(tracks: List<Track>, limit: Int = RECENTLY_ADDED_LIMIT): List<Track> =
    tracks.sortedWith(NEWEST_FIRST).take(limit)

/**
 * The tracks for the "never played" collection (i53-b): library tracks whose id is not in [listenedTrackIds], newest
 * [Track.dateAddedSeconds] first, same tie rule as [selectRecentlyAdded] (title case-insensitive, then id). No limit.
 * Empty library gives an empty list; a listened id with no matching library track is ignored.
 *
 * [listenedTrackIds] must be the LISTENED-only ids from #52's history (`ListenRepository.listenedTrackIds`), so a play
 * skipped before the threshold never reaches here. Tap counts are not an input at all.
 */
internal fun selectNeverPlayed(tracks: List<Track>, listenedTrackIds: Set<Long>): List<Track> =
    tracks
        .filter { it.id !in listenedTrackIds }
        .sortedWith(NEWEST_FIRST)
