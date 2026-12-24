package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** The remote catalog (i135-a); see [RemoteTrackEntity]. Nothing here deletes a row. */
@Dao
interface RemoteTrackDao {
    /** The smallest id in the table, or null when it is empty. */
    @Query("SELECT MIN(id) FROM remote_track")
    suspend fun minId(): Long?

    @Query("SELECT * FROM remote_track WHERE remoteId = :remoteId")
    suspend fun findByRemoteId(remoteId: String): RemoteTrackEntity?

    /** Insert or replace by primary key. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: RemoteTrackEntity)

    /** Every row, ordered by id. */
    @Query("SELECT * FROM remote_track ORDER BY id")
    suspend fun allOnce(): List<RemoteTrackEntity>

    /**
     * Sets `missing = 1` where `lastSeenAt <> syncStartedAt` (every row the sync saw has exactly that stamp, so this also
     * holds if the clock went backwards since an older sync). Deletes nothing.
     */
    @Query("UPDATE remote_track SET missing = 1 WHERE lastSeenAt <> :syncStartedAt")
    suspend fun markMissingSeenBefore(syncStartedAt: Long)
}
