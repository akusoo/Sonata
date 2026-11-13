package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.db.OnlineAlbumArtDao
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.db.OnlineGenreDao
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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
    /** A result was cached (FOUND or NOT_FOUND), or a clear / remove / cover choice overtook the fetch mid-download and nothing was written. */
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
    // File work (downloads, renames, deletes) runs here; injectable so tests keep it on their own scheduler.
    private val io: CoroutineDispatcher = Dispatchers.IO,
    // CONTRACT STUB (i117-a): the online genre cache, emptied by clearOnlineData. SonataApplication must pass
    // SonataDatabase.onlineGenreDao() once the DAO is registered; the TODO default only fails if it is left out.
    private val genreDao: OnlineGenreDao = TODO("i117-a contract stub: pass the online_genre DAO"),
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
        val startRow = dao.get(albumKey)
        fun failure() = if (allowed()) OnlineFetchOutcome.Failed else OnlineFetchOutcome.Blocked

        if (!allowed()) return OnlineFetchOutcome.Blocked
        val results = api.searchReleases(album.title, album.artist) ?: return failure()

        val resolution = resolveFrontArt(album, results, lookupFront = { id ->
            if (allowed()) api.frontArtFlag(id) else null
        }, includeUnverifiedCandidates = true)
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
                // Download beside the cached file, and move it in only under the lock once no decision has overtaken
                // this fetch: a Remove or Change cover during the download must not be overwritten.
                val staging = File(artDir, "${onlineArtFileName(albumKey)}.fetch")
                val ok = try {
                    api.downloadFront500(match.releaseId, staging)
                } catch (e: CancellationException) {
                    withContext(NonCancellable + io) { staging.delete() }
                    throw e
                }
                if (!ok) {
                    withContext(NonCancellable + io) { staging.delete() }
                    return failure()
                }
                mutex.withLock {
                    val current = dao.get(albumKey)
                    val overtaken = generation != startGeneration ||
                        current?.status == OnlineArtStatus.REMOVED.name ||
                        (current?.status == OnlineArtStatus.FOUND.name && current.releaseId != startRow?.releaseId)
                    if (overtaken) {
                        // A clear, a remove or a cover choice ran while the download was in flight: drop the file.
                        withContext(NonCancellable + io) { staging.delete() }
                    } else {
                        val target = imageFile(albumKey)
                        val moved = withContext(io) {
                            target.delete()
                            staging.renameTo(target)
                        }
                        if (!moved) {
                            withContext(NonCancellable + io) { staging.delete() }
                            return failure()
                        }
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
     * The release ids the album's row remembers (best first), for the "change cover" sheet. Empty when there is no
     * row. Kept through REMOVED, so a removed album can still be given a cover.
     */
    suspend fun candidateIdsFor(albumKey: String): List<String> =
        dao.get(albumKey)?.candidateIds?.split(",")?.filter { it.isNotBlank() }.orEmpty()

    /** The release id whose cover the album shows now (a FOUND row), so the sheet can leave it out; null otherwise. */
    suspend fun currentReleaseIdFor(albumKey: String): String? =
        dao.get(albumKey)?.takeIf { it.status == OnlineArtStatus.FOUND.name }?.releaseId

    /**
     * One candidate's front-500 image bytes for the "change cover" sheet, fetched on demand through the same client,
     * gate and limiter as [chooseCover] and never stored: no row is written and the album's cached file is not
     * touched. Null when the gate is closed ([allowed]) or the download fails (the sheet leaves that candidate out).
     */
    suspend fun candidateThumbnail(releaseId: String, allowed: () -> Boolean): ByteArray? {
        if (!allowed()) return null
        val temp = File(artDir, "thumb-$releaseId.tmp")
        return try {
            if (!api.downloadFront500(releaseId, temp)) null else withContext(io) { temp.readBytes() }
        } catch (_: java.io.IOException) {
            null
        } finally {
            withContext(NonCancellable + io) { temp.delete() }
        }
    }

    /**
     * "Change cover": downloads the front-500 image of [releaseId] over the cached file and stores a FOUND row with
     * that release id (the candidate ids are kept). A REMOVED album comes back this way. Returns
     * [OnlineFetchOutcome.Failed] (old cover and row untouched) when the download fails, and
     * [OnlineFetchOutcome.Blocked] when [allowed] says no before the download.
     */
    suspend fun chooseCover(albumKey: String, releaseId: String, allowed: () -> Boolean): OnlineFetchOutcome {
        if (!allowed()) return OnlineFetchOutcome.Blocked
        val startGeneration = mutex.withLock { generation }
        // Download beside the cached file first, so a failed or cancelled download leaves the old cover alone.
        val staging = File(artDir, "${onlineArtFileName(albumKey)}.choose")
        val ok = try {
            api.downloadFront500(releaseId, staging)
        } catch (e: CancellationException) {
            staging.delete()
            throw e
        }
        if (!ok) {
            staging.delete()
            return if (allowed()) OnlineFetchOutcome.Failed else OnlineFetchOutcome.Blocked
        }
        mutex.withLock {
            if (generation != startGeneration) {
                // "Clear online data" ran while the download was in flight: nothing was stored.
                staging.delete()
                return OnlineFetchOutcome.Failed
            }
            val target = imageFile(albumKey)
            val moved = withContext(io) {
                target.delete()
                staging.renameTo(target)
            }
            if (!moved) {
                staging.delete()
                return OnlineFetchOutcome.Failed
            }
            val existing = dao.get(albumKey)
            dao.upsert(
                OnlineAlbumArtEntity(
                    albumKey = albumKey,
                    status = OnlineArtStatus.FOUND.name,
                    releaseId = releaseId,
                    releaseGroupId = existing?.releaseGroupId,
                    candidateIds = existing?.candidateIds,
                    fetchedAt = now(),
                ),
            )
            // Same album key, new file: the memory cache must not hand back the old bitmap.
            _cacheEpoch.update { it + 1 }
        }
        return OnlineFetchOutcome.Done
    }

    /**
     * "Remove online cover": deletes the cached file and stores a REMOVED row (candidate ids kept, release id
     * cleared). A REMOVED album is never queried again automatically.
     */
    suspend fun removeCover(albumKey: String) {
        mutex.withLock {
            withContext(io) { imageFile(albumKey).delete() }
            dao.upsert(
                OnlineAlbumArtEntity(
                    albumKey = albumKey,
                    status = OnlineArtStatus.REMOVED.name,
                    releaseId = null,
                    releaseGroupId = null,
                    candidateIds = dao.get(albumKey)?.candidateIds,
                    fetchedAt = now(),
                ),
            )
        }
        // The album's image went away: a later choice for the same key must not show the removed bitmap.
        _cacheEpoch.update { it + 1 }
    }

    /**
     * "Clear online data": deletes the FOUND and NOT_FOUND rows and the whole `online-art` folder, but keeps the
     * REMOVED rows (the user's own decisions, not fetched data). i117-a extends this same function. A fetch in flight at that moment writes nothing.
     */
    suspend fun clearOnlineData() {
        mutex.withLock {
            generation++
            dao.deleteFetched()
            withContext(io) { artDir.deleteRecursively() }
        }
        _cacheEpoch.update { it + 1 }
        onCleared()
    }
}
