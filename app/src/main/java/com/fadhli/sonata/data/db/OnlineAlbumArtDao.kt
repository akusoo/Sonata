package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Online album art cache rows (i116-a); see [OnlineAlbumArtEntity]. */
@Dao
interface OnlineAlbumArtDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: OnlineAlbumArtEntity)

    @Query("SELECT * FROM online_album_art WHERE albumKey = :albumKey")
    suspend fun get(albumKey: String): OnlineAlbumArtEntity?

    @Query("SELECT * FROM online_album_art")
    suspend fun allOnce(): List<OnlineAlbumArtEntity>

    /** Every row; re-emits on change (i116-b reads FOUND rows from here). */
    @Query("SELECT * FROM online_album_art")
    fun all(): Flow<List<OnlineAlbumArtEntity>>

    @Query("DELETE FROM online_album_art")
    suspend fun deleteAll()

    /** "Clear online data" (i116-c): fetched rows (FOUND, NOT_FOUND) go, the user's REMOVED decisions stay. */
    @Query("DELETE FROM online_album_art WHERE status != 'REMOVED'")
    suspend fun deleteFetched()

    /** Backup restore "Replace" (i116-c): drops only the REMOVED rows. */
    @Query("DELETE FROM online_album_art WHERE status = 'REMOVED'")
    suspend fun deleteRemoved()
}
