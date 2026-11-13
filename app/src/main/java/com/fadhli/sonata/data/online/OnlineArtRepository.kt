package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.db.OnlineAlbumArtDao
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The cached state of one album. */
data class OnlineArtRow(val status: OnlineArtStatus, val fetchedAt: Long)

sealed interface OnlineFetchOutcome {
    /** A result was cached (FOUND or NOT_FOUND), or a clear happened mid-fetch and nothing was written. */
    data object Done : OnlineFetchOutcome

    /** Temporary failure (network, server, bad download): nothing cached, try again later. */
    data object Failed : OnlineFetchOutcome

    /** The gate said no mid-fetch: nothing cached, not a failure. */
    data object Blocked : OnlineFetchOutcome
}

/** What [OnlineArtQueue] needs from the data layer; an interface so the queue tests run on a fake. */
interface OnlineArtBackend {
    suspend fun rowFor(albumKey: String): OnlineArtRow?

    /** Matches and downloads one album. [allowed] is the network gate, checked before every request. */
    suspend fun fetch(albumKey: String, album: LocalAlbumForMatch, allowed: () -> Boolean): OnlineFetchOutcome
}

/** `<sha1(albumKey) as hex>.jpg`: the image file name for an album; the path is derived, never stored. */
fun onlineArtFileName(albumKey: String): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(albumKey.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) } + ".jpg"
}

/**
 * Online album art (i116-a): matches one album on MusicBrainz, downloads its Cover Art Archive front image into
 * [artDir] (`cacheDir/online-art`) and records the result in `online_album_art`. See `docs/ARCHITECTURE.md`,
 * "Online sources". Never writes to the music files.
 */
class OnlineArtRepository(
    private val dao: OnlineAlbumArtDao,
    private val api: OnlineArtApi,
    private val artDir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val onCleared: () -> Unit = {},
) : OnlineArtBackend {

    /** Guards the cache write against [clearOnlineData]; [generation] changes on every clear. */
    private val mutex = Mutex()
    private var generation = 0

    fun imageFile(albumKey: String): File = File(artDir, onlineArtFileName(albumKey))

    private val _cacheEpoch = MutableStateFlow(0)

    /** Bumped by every [clearOnlineData]; part of the memory-cache key of online art (see [onlineArtCacheKey]). */
    val cacheEpoch: StateFlow<Int> = _cacheEpoch.asStateFlow()

    /**
     * The albums whose online image may be shown right now ([shouldShowOnlineArt] without the switch): FOUND row AND
     * the cached file exists, with that file. Re-emits when a row is written or cleared; the file checks run on IO.
     */
    fun foundArt(): Flow<Map<String, File>> =
        dao.all()
            .map { rows ->
                rows.mapNotNull { row ->
                    val file = imageFile(row.albumKey)
                    val status = runCatching { OnlineArtStatus.valueOf(row.status) }.getOrNull()
                    if (shouldShowOnlineArt(switchOn = true, status = status, fileExists = file.exists())) row.albumKey to file else null
                }.toMap()
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    override suspend fun rowFor(albumKey: String): OnlineArtRow? =
        dao.get(albumKey)?.let { row ->
            val status = runCatching { OnlineArtStatus.valueOf(row.status) }.getOrNull() ?: return null
            OnlineArtRow(status, row.fetchedAt)
        }

    override suspend fun fetch(albumKey: String, album: LocalAlbumForMatch, allowed: () -> Boolean): OnlineFetchOutcome {
        val startGeneration = mutex.withLock { generation }
        fun failure() = if (allowed()) OnlineFetchOutcome.Failed else OnlineFetchOutcome.Blocked

        if (!allowed()) return OnlineFetchOutcome.Blocked
        val results = api.searchReleases(album.title, album.artist) ?: return failure()

        val resolution = resolveFrontArt(album, results, lookupFront = { id ->
            if (allowed()) api.frontArtFlag(id) else null
        })
        val match = when (resolution) {
            FrontArtResolution.Failed -> return failure()
            is FrontArtResolution.Resolved -> resolution.match
        }

        when (match) {
            OnlineAlbumMatch.NotFound -> mutex.withLock {
                if (generation == startGeneration) {
                    dao.upsert(OnlineAlbumArtEntity(albumKey, OnlineArtStatus.NOT_FOUND.name, null, null, null, now()))
                }
            }
            is OnlineAlbumMatch.Found -> {
                if (!allowed()) return OnlineFetchOutcome.Blocked
                val file = imageFile(albumKey)
                if (!api.downloadFront500(match.releaseId, file)) return failure()
                mutex.withLock {
                    if (generation != startGeneration) {
                        // "Clear online data" ran while this download was in flight: drop the file, write no row.
                        file.delete()
                    } else {
                        dao.upsert(
                            OnlineAlbumArtEntity(
                                albumKey = albumKey,
                                status = OnlineArtStatus.FOUND.name,
                                releaseId = match.releaseId,
                                releaseGroupId = match.releaseGroupId,
                                candidateIds = match.candidateIds.joinToString(","),
                                fetchedAt = now(),
                            ),
                        )
                    }
                }
            }
        }
        return OnlineFetchOutcome.Done
    }

    /**
     * CONTRACT STUB (i116-c). The release ids the album's row remembers (best first), for the "change cover" sheet.
     * Empty when there is no row. Kept through REMOVED, so a removed album can still be given a cover.
     */
    suspend fun candidateIdsFor(albumKey: String): List<String> = TODO("i116-c: not implemented yet")

    /**
     * CONTRACT STUB (i116-c). "Change cover": downloads the front-500 image of [releaseId] over the cached file and
     * stores a FOUND row with that release id (the candidate ids are kept). A REMOVED album comes back this way.
     * Returns [OnlineFetchOutcome.Failed] (old cover and row untouched) when the download fails, and
     * [OnlineFetchOutcome.Blocked] when [allowed] says no before the download.
     */
    suspend fun chooseCover(albumKey: String, releaseId: String, allowed: () -> Boolean): OnlineFetchOutcome =
        TODO("i116-c: not implemented yet")

    /**
     * CONTRACT STUB (i116-c). "Remove online cover": deletes the cached file and stores a REMOVED row (candidate ids
     * kept, release id cleared). A REMOVED album is never queried again automatically.
     */
    suspend fun removeCover(albumKey: String): Unit = TODO("i116-c: not implemented yet")

    /**
     * "Clear online data": deletes every `online_album_art` row (REMOVED included) and the whole `online-art` folder.
     * i117-a extends this same function. A fetch in flight at that moment writes nothing.
     */
    suspend fun clearOnlineData() {
        mutex.withLock {
            generation++
            dao.deleteAll()
            withContext(Dispatchers.IO) { artDir.deleteRecursively() }
        }
        _cacheEpoch.update { it + 1 }
        onCleared()
    }
}
