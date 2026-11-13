package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Online genre rows (i117-a); see [OnlineGenreEntity]. */
@Dao
interface OnlineGenreDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: OnlineGenreEntity)

    @Query("SELECT * FROM online_genre WHERE `key` = :key")
    suspend fun get(key: String): OnlineGenreEntity?

    @Query("SELECT * FROM online_genre")
    suspend fun allOnce(): List<OnlineGenreEntity>

    /** Every row; re-emits on change (the overlay reads its cache from here). */
    @Query("SELECT * FROM online_genre")
    fun all(): Flow<List<OnlineGenreEntity>>

    /** "Clear online data" (i117-a): every online genre row goes, fetched and NOT_FOUND alike. */
    @Query("DELETE FROM online_genre")
    suspend fun deleteAll()
}
