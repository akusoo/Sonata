package com.fadhli.sonata.data.playcount

import com.fadhli.sonata.data.db.PlayCountDao
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** How many tracks the Library's "most played" strip shows. */
internal const val MOST_PLAYED_LIMIT = 10

/** How many tracks the "most played" collection page shows (i53-a). */
internal const val MOST_PLAYED_PAGE_LIMIT = 100

/**
 * Joins Room's tap counts ([PlayCountDao]) with the live library, like
 * [com.fadhli.sonata.data.favorites.FavoriteRepository]: a count row stores only a track id, so
 * tracks are resolved against the current library and a deleted file just stops appearing (no
 * cleanup job).
 */
class PlayCountRepository(
    private val playCountDao: PlayCountDao,
    private val mediaLibraryRepository: MediaLibraryRepository,
) {

    /**
     * Up to [limit] tracks, most tapped first ([MOST_PLAYED_LIMIT] for the strip, [MOST_PLAYED_PAGE_LIMIT] for the
     * collection page). Re-emits when counts or the library change.
     *
     * STUB (i53-a contract, tests-first): [limit] is accepted but ignored, so this still returns the strip's ten.
     * The i53-a implementation passes [limit] through to [selectMostPlayed].
     */
    @Suppress("UNUSED_PARAMETER")
    fun mostPlayed(limit: Int = MOST_PLAYED_LIMIT): Flow<List<Track>> =
        combine(playCountDao.all(), mediaLibraryRepository.tracks()) { counts, tracks ->
            selectMostPlayed(counts, tracks.associateBy { it.id })
        }

    /**
     * Tap count per track id, for smart shuffle's signals (i67-a). Tracks never tapped have no entry. Not joined
     * with the library: the picker only looks up tracks it already has, so a deleted file's row is just unused.
     */
    fun tapCounts(): Flow<Map<Long, Int>> =
        playCountDao.all().map { rows -> rows.associate { it.trackId to it.count } }

    /** Counts one deliberate tap of [trackId]; the clock is read here, not in the DAO. */
    suspend fun recordTap(trackId: Long) {
        playCountDao.recordTap(trackId, System.currentTimeMillis())
    }
}

/**
 * The tracks for the strip: [counts] ordered by count (desc), ties by [PlayCountEntity.lastTappedAt]
 * (most recent first), resolved against [tracksById]. A track missing from the library is skipped
 * and the [limit] applies after skipping, so a deleted file never costs a slot.
 */
internal fun selectMostPlayed(
    counts: List<PlayCountEntity>,
    tracksById: Map<Long, Track>,
    limit: Int = MOST_PLAYED_LIMIT,
): List<Track> =
    counts
        .sortedWith(compareByDescending<PlayCountEntity> { it.count }.thenByDescending { it.lastTappedAt })
        .mapNotNull { tracksById[it.trackId] }
        .take(limit)
