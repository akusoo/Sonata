package com.fadhli.sonata.data.playlist

import com.fadhli.sonata.data.db.PlaylistDao
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.db.PlaylistTrackEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

/**
 * Joins Room's playlist membership/ordering data ([PlaylistDao]) with the
 * live library ([MediaLibraryRepository]) to answer "what tracks are in
 * this playlist, in order" — [PlaylistTrackEntity] only stores a `trackId`
 * + `position`, never a copy of track data (see `docs/ARCHITECTURE.md`'s
 * data layer split), so a playlist detail screen needs this repository to
 * resolve those IDs against the current library rather than reading track
 * data out of Room directly.
 *
 * Manual constructor injection, no DI framework, no interface — matches
 * `docs/CONVENTIONS.md` and the precedent set by [MediaLibraryRepository]
 * (the only implementation, exercised directly in tests).
 */
class PlaylistRepository(
    private val playlistDao: PlaylistDao,
    private val mediaLibraryRepository: MediaLibraryRepository,
) {

    /** All playlists, name + metadata only — no track-count join, keeps the playlists list screen simple. */
    fun playlists(): Flow<List<PlaylistEntity>> = playlistDao.playlists()

    /**
     * [playlistId]'s tracks, resolved to full [Track] data and in playlist
     * order. Re-emits whenever either the playlist's membership/ordering
     * changes or the underlying library changes (a track being deleted from
     * disk, for instance, drops it from every playlist's emission here
     * without any explicit cleanup of the Room row — see
     * [resolveOrderedTracks]).
     */
    fun playlistTracks(playlistId: Long): Flow<List<Track>> =
        combine(
            playlistDao.playlistTracks(playlistId),
            mediaLibraryRepository.tracks(),
        ) { entries, tracks ->
            resolveOrderedTracks(entries, tracks.associateBy { it.id })
        }

    /**
     * Track count per playlist id, for the add-to-list sheet. A playlist with no tracks is absent from the
     * map (read it as 0). Counts stored entries, so a track deleted from disk still counts until it is
     * removed from the playlist.
     */
    fun playlistTrackCounts(): Flow<Map<Long, Int>> =
        playlistDao.playlistTrackCounts().map { rows -> rows.associate { it.playlistId to it.trackCount } }

    /** Creates a playlist named [name], returning its new row ID. */
    suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()))

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        playlistDao.renamePlaylist(playlistId, name)
    }

    /** Pins [playlistId], stamped with the current time — pin order is most recently pinned first. */
    suspend fun pinPlaylist(playlistId: Long) {
        playlistDao.setPlaylistPinnedAt(playlistId, System.currentTimeMillis())
    }

    /** Clears [playlistId]'s pin; it drops out of the pinned list but stays in the full list. */
    suspend fun unpinPlaylist(playlistId: Long) {
        playlistDao.setPlaylistPinnedAt(playlistId, null)
    }

    /** Deletes the playlist; its membership rows cascade with it (see [PlaylistDao.deletePlaylist]). */
    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        playlistDao.addTrackToPlaylist(playlistId, trackId)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    /** Moves the track at [fromIndex] to [toIndex] within [playlistId] — the position math lives in [PlaylistDao]. */
    suspend fun reorderTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        playlistDao.reorderPlaylistTrack(playlistId, fromIndex, toIndex)
    }

    // --- i55-a M3U import/export (the file side lives in `data/m3u/`) ---

    /**
     * Creates a playlist named [name] holding [trackIds] in that order (positions 0..n-1), in ONE transaction.
     * A track id that repeats keeps its first place (a playlist holds a track once). Returns the new playlist's id.
     */
    suspend fun importPlaylist(name: String, trackIds: List<Long>): Long =
        playlistDao.importPlaylist(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()), trackIds.distinct())

    /**
     * Removes every track row of [playlistId] and inserts [trackIds] in order, in ONE transaction. The playlist
     * row itself (name, pin, createdAt) is kept.
     */
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        playlistDao.replacePlaylistTracks(playlistId, trackIds.distinct())
    }

    /**
     * The playlist whose name equals [name] case-insensitively after trimming, or null. Compared in Kotlin, not
     * SQL, because SQLite only folds the case of ASCII letters; the playlist list is small.
     */
    suspend fun playlistByName(name: String): PlaylistEntity? {
        val wanted = name.trim().lowercase(Locale.ROOT)
        return playlistDao.playlistsOnce().firstOrNull { it.name.trim().lowercase(Locale.ROOT) == wanted }
    }

    /**
     * [playlistId]'s tracks in playlist order, resolved against the unfiltered library (`allTracks()`), so a track
     * hidden by the library filter is still exported. Tracks no longer on the phone are left out.
     */
    suspend fun exportTracks(playlistId: Long): List<Track> {
        val entries = playlistDao.playlistTracksOnce(playlistId)
        val library = mediaLibraryRepository.allTracks().first()
        return resolveOrderedTracks(entries, library.associateBy { it.id })
    }

    /**
     * Which playlists currently contain [trackId] — a one-shot lookup for
     * the "add to playlist" bottom sheet to render toggle/checkmark state
     * per playlist when it opens.
     */
    suspend fun playlistIdsContaining(trackId: Long): Set<Long> =
        playlistDao.playlistIdsContaining(trackId).toSet()
}

/**
 * Resolves [entries] (a playlist's ordered membership rows) against
 * [tracksById] (the current library, keyed by MediaStore track ID),
 * preserving [entries]' order — not [tracksById]'s iteration order, which
 * is unspecified for a `Map`.
 *
 * A track referenced by [entries] that's missing from [tracksById] (its
 * file was deleted, or MediaStore otherwise no longer reports it) is
 * silently dropped rather than surfaced as null/a placeholder row — a
 * playlist referencing a since-deleted file should just quietly not show
 * that row.
 *
 * Pulled out as a pure function so this join/resolve/filter logic is
 * unit-testable without a real `Flow`/database, matching the precedent set
 * by `data/db/PlaylistTrackOrdering.kt`'s pure position-math functions.
 */
internal fun resolveOrderedTracks(entries: List<PlaylistTrackEntity>, tracksById: Map<Long, Track>): List<Track> =
    entries.mapNotNull { tracksById[it.trackId] }
