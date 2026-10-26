package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Raw play history. The "listened" reads apply the threshold in SQL, with the cap passed in from the one
 * Kotlin constant (`ListenRules.LISTENED_CAP_MS`); `ListenRepository` hides that parameter. Use these for
 * "a listen". [allPlaysNewestFirst] is the raw read, skips included.
 */
@Dao
interface ListenDao {

    /** Returns the new row id. */
    @Insert
    suspend fun insert(entity: ListenEntity): Long

    @Query("UPDATE listens SET listenedMs = :listenedMs, durationMs = :durationMs WHERE id = :id")
    suspend fun updateProgress(id: Long, listenedMs: Long, durationMs: Long?)

    /** Listened plays only, newest first. */
    @Query(
        "SELECT * FROM listens WHERE listenedMs >= " +
            "CASE WHEN durationMs IS NULL OR durationMs <= 0 THEN :capMs ELSE MIN(:capMs, durationMs / 2) END " +
            "ORDER BY startedAt DESC, id DESC",
    )
    fun allNewestFirst(capMs: Long): Flow<List<ListenEntity>>

    /**
     * Listened plays starting at or after [fromMillis] (inclusive), with the same threshold as [allNewestFirst].
     * Feeds the statistics range reads (`data/stats`).
     *
     * STUB (i59-a, tests first): deliberately matches nothing. The real query is [allNewestFirst]'s WHERE clause
     * plus `AND startedAt >= :fromMillis`, served by the `startedAt` index.
     */
    @Query("SELECT * FROM listens WHERE 0 = 1 AND startedAt >= :fromMillis AND listenedMs >= :capMs")
    fun listenedSince(fromMillis: Long, capMs: Long): Flow<List<ListenEntity>>

    @Query(
        "SELECT COUNT(*) FROM listens WHERE listenedMs >= " +
            "CASE WHEN durationMs IS NULL OR durationMs <= 0 THEN :capMs ELSE MIN(:capMs, durationMs / 2) END",
    )
    fun listenedCount(capMs: Long): Flow<Int>

    /** Distinct ids of tracks with at least one listened play. */
    @Query(
        "SELECT DISTINCT trackId FROM listens WHERE listenedMs >= " +
            "CASE WHEN durationMs IS NULL OR durationMs <= 0 THEN :capMs ELSE MIN(:capMs, durationMs / 2) END",
    )
    fun listenedTrackIds(capMs: Long): Flow<List<Long>>

    /** Every row including skips, newest first (skip signals, backup). */
    @Query("SELECT * FROM listens ORDER BY startedAt DESC, id DESC")
    fun allPlaysNewestFirst(): Flow<List<ListenEntity>>
}
