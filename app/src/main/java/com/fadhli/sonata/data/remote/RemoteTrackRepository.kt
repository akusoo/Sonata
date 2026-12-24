package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.db.RemoteTrackDao
import com.fadhli.sonata.data.db.RemoteTrackEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The catalog write side the sync uses, behind an interface so the sync test uses a fake. */
interface RemoteCatalog {
    /**
     * Upserts one page of songs seen at [seenAt]. A new `remoteId` gets the next id below every existing id
     * (`min(min(id), 0) - 1`); a known `remoteId` keeps its id. Sets `lastSeenAt = seenAt` and `missing = false`.
     */
    suspend fun upsertPage(songs: List<RemoteSong>, seenAt: Long)

    /** Whether the catalog holds any row (missing ones included). */
    suspend fun hasRows(): Boolean

    /**
     * Marks every row whose `lastSeenAt` differs from [syncStartedAt] as `missing`. Rows are never deleted. Call only after a
     * COMPLETE sync (every page fetched).
     */
    suspend fun markMissingNotSeenSince(syncStartedAt: Long)
}

/**
 * The Room-backed catalog. [inTransaction] wraps one page upsert so a page is all-or-nothing: production passes
 * `database.withTransaction`, the default just runs the block (JVM tests with an in-memory fake DAO).
 */
class RemoteTrackRepository(
    private val dao: RemoteTrackDao,
    private val inTransaction: suspend (suspend () -> Unit) -> Unit = { it() },
) : RemoteCatalog {

    private val idLock = Mutex()

    override suspend fun upsertPage(songs: List<RemoteSong>, seenAt: Long) {
        if (songs.isEmpty()) return
        idLock.withLock {
            inTransaction {
                var nextId = minOf(dao.minId() ?: 0L, 0L) - 1
                for (song in songs) {
                    val existing = dao.findByRemoteId(song.id)
                    val id = existing?.id ?: nextId--
                    dao.upsert(song.toEntity(id, seenAt))
                }
            }
        }
    }

    override suspend fun hasRows(): Boolean = dao.minId() != null

    override suspend fun markMissingNotSeenSince(syncStartedAt: Long) = dao.markMissingSeenBefore(syncStartedAt)

    /** Every row, including missing ones, ordered by id. */
    suspend fun allOnce(): List<RemoteTrackEntity> = dao.allOnce()
}

private fun RemoteSong.toEntity(id: Long, seenAt: Long) = RemoteTrackEntity(
    id = id,
    remoteId = this.id,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    coverArt = coverArt,
    durationMs = durationMs,
    track = track,
    discNumber = discNumber,
    year = year,
    genre = genre,
    suffix = suffix,
    bitRate = bitRate,
    size = size,
    createdAtEpochSeconds = createdAtEpochSeconds,
    artists = artists,
    trackGain = replayGain?.trackGain,
    albumGain = replayGain?.albumGain,
    trackPeak = replayGain?.trackPeak,
    albumPeak = replayGain?.albumPeak,
    lastSeenAt = seenAt,
    missing = false,
)
