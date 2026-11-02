package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Per-track tap counts for the Library's "most played" strip. See [PlayCountEntity]. */
@Dao
interface PlayCountDao {

    /** Every counted track, most tapped first, ties most recently tapped first. */
    @Query("SELECT * FROM play_counts ORDER BY count DESC, lastTappedAt DESC")
    fun all(): Flow<List<PlayCountEntity>>

    @Query("UPDATE play_counts SET count = count + 1, lastTappedAt = :at WHERE trackId = :trackId")
    suspend fun increment(trackId: Long, at: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: PlayCountEntity)

    /**
     * Counts one tap of [trackId] at [at]. An update-then-insert rather than an SQL upsert: the
     * `ON CONFLICT DO UPDATE` form needs SQLite 3.24 (API 30) and minSdk is 26.
     */
    @Transaction
    suspend fun recordTap(trackId: Long, at: Long) {
        if (increment(trackId, at) == 0) insert(PlayCountEntity(trackId, count = 1, lastTappedAt = at))
    }

    @Query("SELECT * FROM play_counts")
    suspend fun allOnce(): List<PlayCountEntity>

    /** Inserts or replaces by track id (backup restore, i99); the caller decides the values. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PlayCountEntity>)

    @Query("DELETE FROM play_counts")
    suspend fun deleteAll()
}
