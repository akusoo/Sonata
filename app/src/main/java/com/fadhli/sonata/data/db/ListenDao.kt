package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * The one SQL threshold rule of a "listened" play, in sync with `ListenRules` (the cap is bound to `:capMs`).
 * Every listened read below uses this expression, so there is no second rule to drift.
 */
private const val LISTENED_WHERE =
    "listenedMs >= " +
        "CASE WHEN durationMs IS NULL OR durationMs <= 0 THEN :capMs ELSE MIN(:capMs, durationMs / 2) END"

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
    @Query("SELECT * FROM listens WHERE $LISTENED_WHERE ORDER BY startedAt DESC, id DESC")
    fun allNewestFirst(capMs: Long): Flow<List<ListenEntity>>

    /**
     * Listened plays starting at or after [fromMillis] (inclusive), with the same threshold as [allNewestFirst].
     * Feeds the statistics range reads (`data/stats`).
     */
    @Query("SELECT * FROM listens WHERE $LISTENED_WHERE AND startedAt >= :fromMillis ORDER BY startedAt DESC, id DESC")
    fun listenedSince(fromMillis: Long, capMs: Long): Flow<List<ListenEntity>>

    /**
     * CONTRACT STUB (i57 tests-first): the real query is `MIN(startedAt)` over the listened plays (drop the
     * `0 AND`). The stub always yields null, so the tests that expect a start fail on the value.
     */
    @Query("SELECT MIN(startedAt) FROM listens WHERE 0 AND $LISTENED_WHERE")
    fun earliestListenedStartedAt(capMs: Long): Flow<Long?>

    /**
     * CONTRACT STUB (i57 tests-first): the real query is the listened plays with `startedAt` BETWEEN
     * [fromMillis] and [toMillis], both ends inclusive (a closed range, as `LongRange`). Drop the `0 AND`.
     * The stub always yields an empty list.
     */
    @Query("SELECT * FROM listens WHERE 0 AND startedAt BETWEEN :fromMillis AND :toMillis AND $LISTENED_WHERE")
    fun listenedBetween(fromMillis: Long, toMillis: Long, capMs: Long): Flow<List<ListenEntity>>

    @Query("SELECT COUNT(*) FROM listens WHERE $LISTENED_WHERE")
    fun listenedCount(capMs: Long): Flow<Int>

    /** Distinct ids of tracks with at least one listened play. */
    @Query("SELECT DISTINCT trackId FROM listens WHERE $LISTENED_WHERE")
    fun listenedTrackIds(capMs: Long): Flow<List<Long>>

    /** Every row including skips, newest first (skip signals, backup). */
    @Query("SELECT * FROM listens ORDER BY startedAt DESC, id DESC")
    fun allPlaysNewestFirst(): Flow<List<ListenEntity>>
}
