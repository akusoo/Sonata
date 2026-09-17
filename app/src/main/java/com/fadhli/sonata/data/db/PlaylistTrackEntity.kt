package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * One track's membership + position within a playlist.
 *
 * [trackId] is the `MediaStore` `_ID` for the track — deliberately **not**
 * a Room foreign key, since the track itself doesn't live in Room (see
 * `docs/ARCHITECTURE.md`'s data layer section: library data comes from
 * `MediaStore`, user data lives in Room, keyed by the MediaStore track ID
 * but never a copy of the track data). Only [playlistId] is a real FK, so
 * deleting a playlist cascades to its membership rows without orphaning
 * anything.
 *
 * Composite primary key (`playlistId`, `trackId`) — a track can only appear
 * once per playlist; re-adding it (`OnConflictStrategy.REPLACE` in
 * [PlaylistDao.insertPlaylistTrack]) moves it rather than duplicating it.
 * No separate `@Index` on `playlistId`: the composite primary key already
 * creates an index with `playlistId` as its leftmost column, which SQLite
 * can use for both the FK cascade and any query filtered on `playlistId`
 * alone — a second explicit index would just double the write-time upkeep
 * for no read benefit.
 *
 * @property position manual ordering within the playlist, 0-based and
 *   monotonically assigned, but **not** guaranteed contiguous — removing a
 *   track ([PlaylistDao.removeTrackFromPlaylist]) leaves a gap rather than
 *   renumbering the rest, and [nextAppendPosition] deliberately doesn't
 *   assume contiguity either (`ORDER BY position ASC` doesn't care about
 *   gaps). [PlaylistDao.reorderPlaylistTrack] is the one place that *does*
 *   renumber everything back to a contiguous 0..n-1 range, as a side effect
 *   of computing new positions after a move, not because gaps are unsafe to
 *   leave.
 */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
)
