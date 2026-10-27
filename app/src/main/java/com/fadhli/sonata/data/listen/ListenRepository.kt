package com.fadhli.sonata.data.listen

import com.fadhli.sonata.data.db.ListenDao
import com.fadhli.sonata.data.db.ListenEntity
import kotlinx.coroutines.flow.Flow

/**
 * Raw play history over [ListenDao]. Writes come from `PlaybackService`'s `ListenTracker`; the listened-only
 * reads hide the threshold cap (always [ListenRules.LISTENED_CAP_MS]).
 */
class ListenRepository(private val listenDao: ListenDao) {

    /** Inserts the row for a new play instance with zero listened time and returns its id. */
    suspend fun start(trackId: Long, startedAt: Long, durationMs: Long?, source: ListenSource): Long =
        listenDao.insert(
            ListenEntity(
                trackId = trackId,
                startedAt = startedAt,
                listenedMs = 0L,
                durationMs = durationMs,
                source = source.name,
            ),
        )

    suspend fun updateProgress(id: Long, listenedMs: Long, durationMs: Long?) {
        listenDao.updateProgress(id, listenedMs, durationMs)
    }

    /** Listened plays only, newest first. */
    fun listenedPlays(): Flow<List<ListenEntity>> = listenDao.allNewestFirst(ListenRules.LISTENED_CAP_MS)

    /**
     * Listened plays starting at or after [fromMillis] (epoch millis, inclusive), newest first.
     */
    fun listenedSince(fromMillis: Long): Flow<List<ListenEntity>> =
        listenDao.listenedSince(fromMillis, ListenRules.LISTENED_CAP_MS)

    /**
     * CONTRACT STUB (i57 tests-first). Epoch millis of the oldest LISTENED play, or null when there is none.
     * Skips are not considered.
     */
    fun earliestListenedAt(): Flow<Long?> = TODO("i57: ListenRepository.earliestListenedAt is a contract stub")

    /**
     * CONTRACT STUB (i57 tests-first). Listened plays starting in [fromMillis]..[toMillis], both ends inclusive,
     * newest first.
     */
    fun listenedBetween(fromMillis: Long, toMillis: Long): Flow<List<ListenEntity>> =
        TODO("i57: ListenRepository.listenedBetween is a contract stub")

    fun listenedCount(): Flow<Int> = listenDao.listenedCount(ListenRules.LISTENED_CAP_MS)

    fun listenedTrackIds(): Flow<List<Long>> = listenDao.listenedTrackIds(ListenRules.LISTENED_CAP_MS)

    /** Every raw play, skips included. */
    fun allPlays(): Flow<List<ListenEntity>> = listenDao.allPlaysNewestFirst()
}
