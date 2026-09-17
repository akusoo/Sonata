package com.fadhli.sonata.data.favorites

import com.fadhli.sonata.data.db.FavoriteDao
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Joins Room's favorited-track IDs ([FavoriteDao]) with the live library
 * ([MediaLibraryRepository]) to answer "which tracks are liked, in
 * liked-at order" — [com.fadhli.sonata.data.db.FavoriteEntity] only stores a
 * `trackId` + `addedAt`, never a copy of track data (see
 * `docs/ARCHITECTURE.md`'s data layer split), so a Favorites screen needs
 * this repository to resolve those IDs against the current library rather
 * than reading track data out of Room directly.
 *
 * Manual constructor injection, no DI framework, no interface — matches
 * `docs/CONVENTIONS.md` and the precedent set by
 * [com.fadhli.sonata.data.playlist.PlaylistRepository].
 */
class FavoriteRepository(
    private val favoriteDao: FavoriteDao,
    private val mediaLibraryRepository: MediaLibraryRepository,
) {

    /**
     * All favorited tracks, most-recently-liked first, resolved to full
     * [Track] data. Re-emits whenever either the favorited ID set changes or
     * the underlying library changes (a track being deleted from disk, for
     * instance, drops it from this emission without any explicit cleanup of
     * the Room row — see [resolveFavoriteTracks]).
     */
    fun favorites(): Flow<List<Track>> =
        combine(
            favoriteDao.favoriteTrackIds(),
            mediaLibraryRepository.tracks(),
        ) { trackIds, tracks ->
            resolveFavoriteTracks(trackIds, tracks.associateBy { it.id })
        }

    /** Whether [trackId] is currently favorited — for a like-toggle button's state. */
    fun isFavorite(trackId: Long): Flow<Boolean> = favoriteDao.isFavorite(trackId)

    /**
     * The full set of favorited track IDs, cheaply checkable per row — for a
     * screen rendering many tracks (the library) that needs to know which
     * are favorited without re-querying [isFavorite] per row.
     */
    fun favoriteTrackIds(): Flow<Set<Long>> = favoriteDao.favoriteTrackIds().map { it.toSet() }

    /** Flips [trackId]'s favorite status, reading the clock here rather than inside the DAO. */
    suspend fun toggleFavorite(trackId: Long) {
        favoriteDao.toggleFavorite(trackId, addedAt = System.currentTimeMillis())
    }
}

/**
 * Resolves [trackIds] (favorited-track IDs, already ordered most-recently-
 * liked first) against [tracksById] (the current library, keyed by
 * MediaStore track ID), preserving [trackIds]' order — not [tracksById]'s
 * iteration order, which is unspecified for a `Map`.
 *
 * A track referenced by [trackIds] that's missing from [tracksById] (its
 * file was deleted, or MediaStore otherwise no longer reports it) is
 * silently dropped rather than surfaced as null/a placeholder row — a
 * favorite referencing a since-deleted file should just quietly not show
 * that row.
 *
 * Pulled out as a pure function so this join/resolve/filter logic is
 * unit-testable without a real `Flow`/database, matching
 * `data/playlist/PlaylistRepository.resolveOrderedTracks`'s precedent.
 */
internal fun resolveFavoriteTracks(trackIds: List<Long>, tracksById: Map<Long, Track>): List<Track> =
    trackIds.mapNotNull { tracksById[it] }
