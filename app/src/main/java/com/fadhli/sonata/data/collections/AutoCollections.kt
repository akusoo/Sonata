package com.fadhli.sonata.data.collections

import com.fadhli.sonata.data.model.Track

/** How many tracks the "recently added" collection page holds: the newest 100. */
internal const val RECENTLY_ADDED_LIMIT = 100

/**
 * The tracks for the "recently added" collection: newest [Track.dateAddedSeconds] first, ties by title
 * (case-insensitive), then by id so the order is stable, at most [limit]. Empty in, empty out.
 */
internal fun selectRecentlyAdded(tracks: List<Track>, limit: Int = RECENTLY_ADDED_LIMIT): List<Track> =
    tracks
        .sortedWith(
            compareByDescending<Track> { it.dateAddedSeconds }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                .thenBy { it.id },
        )
        .take(limit)
