package com.fadhli.sonata.data.collections

import com.fadhli.sonata.data.model.Track

/** How many tracks the "recently added" collection page holds: the newest 100. */
internal const val RECENTLY_ADDED_LIMIT = 100

/**
 * STUB (i53-a contract, tests-first): signature only, the real selection is not written yet.
 *
 * The tracks for the "recently added" collection: newest [Track.dateAddedSeconds] first, ties by title
 * (case-insensitive), then by id, at most [limit]. Empty in, empty out.
 */
internal fun selectRecentlyAdded(tracks: List<Track>, limit: Int = RECENTLY_ADDED_LIMIT): List<Track> =
    TODO("i53-a: selectRecentlyAdded is not implemented yet")
