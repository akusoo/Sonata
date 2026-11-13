package com.fadhli.sonata.data.db

import kotlinx.coroutines.flow.Flow

// CONTRACT STUB (i117-a, written by the test-writer). The playback-engineer adds the Room annotations
// (@Dao, @Insert(onConflict = REPLACE), @Query("... online_genre ...")) and registers it in SonataDatabase as
// onlineGenreDao(). Method names and shapes are what FakeOnlineGenreDao implements in the tests.

/** Online genre rows (i117-a); see [OnlineGenreEntity]. */
interface OnlineGenreDao {
    suspend fun upsert(row: OnlineGenreEntity)

    suspend fun get(key: String): OnlineGenreEntity?

    suspend fun allOnce(): List<OnlineGenreEntity>

    /** Every row; re-emits on change (the overlay reads its cache from here). */
    fun all(): Flow<List<OnlineGenreEntity>>

    /** "Clear online data" (i117-a): every online genre row goes, fetched and NOT_FOUND alike. */
    suspend fun deleteAll()
}
