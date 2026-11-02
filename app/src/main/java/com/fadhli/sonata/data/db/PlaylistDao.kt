package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Playlist CRUD + membership/ordering.
 *
 * Kept thin on purpose: the abstract methods are one query each, and the
 * two default methods ([addTrackToPlaylist], [reorderPlaylistTrack]) that
 * compose them only sequence calls — the actual position-assignment math
 * lives in pure, unit-tested functions in `PlaylistTrackOrdering.kt`
 * ([nextAppendPosition], [reordered]). See `docs/ROADMAP.md`'s Phase 2 Room
 * entry: the DAO round-trip itself (does `@Insert`/`@Query` really persist
 * and return the right rows) isn't covered by a JVM test — this project has
 * no Robolectric. The pin/rename/delete queries are exercised on a real
 * database by `SonataDatabaseMigrationTest` (`androidTest`); the rest need
 * manual/real-device verification.
 */
@Dao
interface PlaylistDao {

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    /**
     * Sets [playlistId]'s pin time; null unpins it. Touches only `pinnedAt`,
     * so renaming (which only writes `name`) keeps a playlist's pin, and
     * deleting the row removes the pin along with it.
     */
    @Query("UPDATE playlists SET pinnedAt = :pinnedAt WHERE id = :playlistId")
    suspend fun setPlaylistPinnedAt(playlistId: Long, pinnedAt: Long?)

    /**
     * Deletes the playlist and, via the `ON DELETE CASCADE` on
     * [PlaylistTrackEntity.playlistId], all of its membership rows —
     * nothing else needs to clean those up separately.
     */
    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun playlists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun playlist(playlistId: Long): Flow<PlaylistEntity?>

    /** A playlist's tracks, in manual order — what a playlist detail screen collects. */
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    fun playlistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    /** How many tracks each non-empty playlist holds; playlists with no tracks have no row. */
    @Query("SELECT playlistId, COUNT(*) AS trackCount FROM playlist_tracks GROUP BY playlistId")
    fun playlistTrackCounts(): Flow<List<PlaylistTrackCount>>

    /**
     * One-shot lookup of which playlists already contain [trackId] — what
     * an "add to playlist" bottom sheet needs to render toggle/checkmark
     * state per playlist when it opens.
     */
    @Query("SELECT playlistId FROM playlist_tracks WHERE trackId = :trackId")
    suspend fun playlistIdsContaining(trackId: Long): List<Long>

    /** One-shot read used internally by [addTrackToPlaylist]/[reorderPlaylistTrack] to compute new positions. */
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun playlistTracksOnce(playlistId: Long): List<PlaylistTrackEntity>

    /** One-shot read of every playlist, for the case-insensitive name lookup behind M3U import (i55-a). */
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun playlistsOnce(): List<PlaylistEntity>

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracks(playlistId: Long)

    @Insert
    suspend fun insertPlaylistTracks(playlistTracks: List<PlaylistTrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(playlistTrack: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Update
    suspend fun updatePlaylistTracks(playlistTracks: List<PlaylistTrackEntity>)

    /**
     * Adds [trackId] to the end of [playlistId]'s track list. Re-adding a
     * track already in the playlist moves it to the end instead of
     * duplicating it (`OnConflictStrategy.REPLACE` on the composite key).
     */
    @Transaction
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val position = nextAppendPosition(playlistTracksOnce(playlistId).map { it.position })
        insertPlaylistTrack(PlaylistTrackEntity(playlistId, trackId, position))
    }

    /**
     * Moves the track currently at [fromIndex] to [toIndex] within
     * [playlistId]'s ordered track list, renumbering every row's
     * [PlaylistTrackEntity.position] to stay 0-based and contiguous — the
     * manual-reorder gesture a playlist detail screen (next roadmap item)
     * drives.
     */
    @Transaction
    suspend fun reorderPlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val current = playlistTracksOnce(playlistId)
        val reorderedTracks = reordered(current, fromIndex, toIndex)
        updatePlaylistTracks(reorderedTracks.mapIndexed { index, track -> track.copy(position = index) })
    }

    /**
     * Creates [playlist] and its membership rows in ONE transaction (i55-a M3U import): either the playlist
     * exists with all of [trackIds] at positions 0..n-1 in that order, or nothing was written. [trackIds] must
     * be distinct (the composite key allows a track once); [PlaylistRepository.importPlaylist] guarantees that.
     * Returns the new playlist's id.
     */
    @Transaction
    suspend fun importPlaylist(playlist: PlaylistEntity, trackIds: List<Long>): Long {
        val playlistId = insertPlaylist(playlist)
        insertPlaylistTracks(trackIds.mapIndexed { index, trackId -> PlaylistTrackEntity(playlistId, trackId, index) })
        return playlistId
    }

    /**
     * Swaps every membership row of [playlistId] for [trackIds] (distinct, positions 0..n-1) in ONE transaction
     * (i55-a). The playlist row itself (name, pin, createdAt) is not touched. If the playlist no longer exists
     * the insert violates the foreign key and the whole transaction rolls back, leaving things as they were.
     */
    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        deletePlaylistTracks(playlistId)
        insertPlaylistTracks(trackIds.mapIndexed { index, trackId -> PlaylistTrackEntity(playlistId, trackId, index) })
    }

    /** Deletes every playlist; the `ON DELETE CASCADE` removes all membership rows too (backup replace, i99). */
    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()
}

/** One row of [PlaylistDao.playlistTrackCounts]: a playlist id and how many track entries it has. */
data class PlaylistTrackCount(val playlistId: Long, val trackCount: Int)
