package com.fadhli.sonata.data.backup

import androidx.room.withTransaction
import com.fadhli.sonata.data.db.FavoriteEntity
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.db.PlaylistTrackEntity
import com.fadhli.sonata.data.db.RatingEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.online.OnlineArtStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class BackupRestoreMode { MERGE, REPLACE }

/** How many items of one kind the file holds that were found in the library ([matched]) and that were not. */
data class BackupCount(val matched: Int, val notFound: Int)

/**
 * What a restore would do, computed without writing anything. [resolved] maps a file ref to the MediaStore id
 * of its match on THIS device (never the id stored in the file, which can point at another song).
 */
data class BackupPreview(
    val data: BackupData,
    val resolved: Map<String, Long>,
    val tracks: BackupCount,
    val favorites: BackupCount,
    val playlistCount: Int,
    val playlistTracks: BackupCount,
    val ratings: BackupCount,
    val playCounts: BackupCount,
    val listens: BackupCount,
    /** True when the file carries settings, which both modes apply. */
    val hasSettings: Boolean,
)

sealed interface BackupPreviewResult {
    data class Ready(val preview: BackupPreview) : BackupPreviewResult

    data class Failed(val error: BackupReadError, val message: String) : BackupPreviewResult
}

/**
 * Backup export and restore (i99). Reads/writes the Room user data (favorites, playlists, ratings, play
 * counts, listens) and the preferences snapshot; library metadata comes from [libraryTracks] (pass the
 * UNFILTERED `allTracks()`), queried lazily on [ioDispatcher].
 *
 * [apply] runs in ONE Room transaction with the settings restore as its last step, so a failure anywhere
 * (including the preferences write) rolls the database back.
 */
class BackupRepository(
    private val database: SonataDatabase,
    private val libraryTracks: () -> Flow<List<Track>>,
    private val preferences: BackupPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Snapshots everything into backup bytes. Items whose track is no longer in the library are left out: a
     * file with no metadata for them could never be matched on restore anyway.
     */
    suspend fun exportBackup(createdAt: Long, appVersionCode: Int): ByteArray = withContext(ioDispatcher) {
        val byId = libraryTracks().first().associateBy { it.id }
        val favorites = database.favoriteDao().allOnce().sortedBy { it.trackId }
        val playlists = database.playlistDao().playlistsOnce().reversed()
        val playlistTracks = playlists.associate { it.id to database.playlistDao().playlistTracksOnce(it.id) }
        val ratings = database.ratingDao().allOnce().sortedBy { it.trackId }
        val playCounts = database.playCountDao().allOnce().sortedBy { it.trackId }
        val listens = database.listenDao().allOnce().sortedWith(compareBy({ it.startedAt }, { it.id }))

        val used = LinkedHashSet<Long>()
        fun refOf(trackId: Long): String? {
            if (trackId !in byId) return null
            used += trackId
            return "t$trackId"
        }

        val data = BackupData(
            createdAt = createdAt,
            appVersionCode = appVersionCode,
            tracks = emptyList(),
            favorites = favorites.mapNotNull { f -> refOf(f.trackId)?.let { BackupFavorite(it, f.addedAt) } },
            playlists = playlists.map { p ->
                BackupPlaylist(
                    name = p.name,
                    createdAt = p.createdAt,
                    pinnedAt = p.pinnedAt,
                    tracks = playlistTracks.getValue(p.id).mapNotNull { refOf(it.trackId) },
                )
            },
            ratings = ratings.mapNotNull { r -> refOf(r.trackId)?.let { BackupRating(it, r.rating, r.updatedAt) } },
            playCounts = playCounts.mapNotNull { c -> refOf(c.trackId)?.let { BackupPlayCount(it, c.count, c.lastTappedAt) } },
            listens = listens.mapNotNull { l ->
                refOf(l.trackId)?.let { BackupListen(it, l.startedAt, l.listenedMs, l.durationMs, l.source) }
            },
            settings = preferences.snapshot(),
            removedOnlineCovers = database.onlineAlbumArtDao().allOnce()
                .filter { it.status == OnlineArtStatus.REMOVED.name }.map { it.albumKey }.sorted(),
        )
        BackupJson.write(
            data.copy(
                tracks = used.sorted().map { id ->
                    val track = byId.getValue(id)
                    BackupTrackRef("t$id", id, track.title, track.artist, track.fileName, track.durationMs)
                },
            ),
        )
    }

    /** Parses [bytes] and matches it against the library. Writes nothing. */
    suspend fun preview(bytes: ByteArray): BackupPreviewResult = withContext(ioDispatcher) {
        when (val read = BackupJson.read(bytes)) {
            is BackupReadResult.Failure -> BackupPreviewResult.Failed(read.error, read.message)
            is BackupReadResult.Success -> {
                val data = read.data
                val matches = BackupTrackMatcher.match(data.tracks, libraryTracks().first())
                val resolved = matches.mapValues { it.value.id }
                BackupPreviewResult.Ready(buildPreview(data, resolved))
            }
        }
    }

    /** Applies [preview] in one transaction. Throws on failure, leaving the database as it was. */
    suspend fun apply(preview: BackupPreview, mode: BackupRestoreMode) {
        withContext(ioDispatcher) {
            database.withTransaction {
                if (mode == BackupRestoreMode.REPLACE) clearAll()
                restoreFavorites(preview)
                restorePlaylists(preview, merge = mode == BackupRestoreMode.MERGE)
                restoreRatings(preview)
                restorePlayCounts(preview, merge = mode == BackupRestoreMode.MERGE)
                restoreListens(preview, merge = mode == BackupRestoreMode.MERGE)
                restoreRemovedCovers(preview)
                preferences.restore(preview.data.settings)
            }
        }
    }

    private fun buildPreview(data: BackupData, resolved: Map<String, Long>): BackupPreview {
        fun count(refs: List<String>) = refs.count { it in resolved }.let { BackupCount(it, refs.size - it) }
        return BackupPreview(
            data = data,
            resolved = resolved,
            tracks = count(data.tracks.map { it.ref }),
            favorites = count(data.favorites.map { it.ref }),
            playlistCount = data.playlists.size,
            playlistTracks = count(data.playlists.flatMap { it.tracks }),
            ratings = count(data.ratings.map { it.ref }),
            playCounts = count(data.playCounts.map { it.ref }),
            listens = count(data.listens.map { it.ref }),
            hasSettings = !data.settings.isEmpty(),
        )
    }

    private suspend fun clearAll() {
        database.favoriteDao().deleteAll()
        database.playlistDao().deleteAllPlaylists()
        database.ratingDao().deleteAll()
        database.playCountDao().deleteAll()
        database.listenDao().deleteAll()
        database.onlineAlbumArtDao().deleteRemoved()
    }

    /**
     * The file's REMOVED album keys become REMOVED rows (a FOUND or NOT_FOUND row for the key turns REMOVED, its
     * candidate ids kept; the cached image file is left to the next "clear online data", it is never shown for a
     * non-FOUND row). Already-REMOVED rows are untouched, so merging the same file twice changes nothing. "Replace"
     * has already dropped the device's REMOVED rows in [clearAll].
     */
    private suspend fun restoreRemovedCovers(preview: BackupPreview) {
        val dao = database.onlineAlbumArtDao()
        val now = System.currentTimeMillis()
        for (key in preview.data.removedOnlineCovers.distinct()) {
            val existing = dao.get(key)
            if (existing?.status == OnlineArtStatus.REMOVED.name) continue
            dao.upsert(OnlineAlbumArtEntity(key, OnlineArtStatus.REMOVED.name, null, null, existing?.candidateIds, now))
        }
    }

    private suspend fun restoreFavorites(preview: BackupPreview) {
        val rows = preview.data.favorites.mapNotNull { f ->
            preview.resolved[f.ref]?.let { FavoriteEntity(it, f.addedAt) }
        }
        database.favoriteDao().insertAllIgnoringExisting(rows)
    }

    private suspend fun restoreRatings(preview: BackupPreview) {
        val rows = preview.data.ratings.mapNotNull { r ->
            if (r.rating !in 1..5) null else preview.resolved[r.ref]?.let { RatingEntity(it, r.rating, r.updatedAt) }
        }
        database.ratingDao().insertAllIgnoringExisting(rows)
    }

    private suspend fun restorePlayCounts(preview: BackupPreview, merge: Boolean) {
        val existing = if (merge) database.playCountDao().allOnce().associateBy { it.trackId } else emptyMap()
        val merged = LinkedHashMap<Long, PlayCountEntity>()
        for (c in preview.data.playCounts) {
            val id = preview.resolved[c.ref] ?: continue
            val current = merged[id] ?: existing[id]
            merged[id] = if (current == null) {
                PlayCountEntity(id, c.count, c.lastTappedAt)
            } else {
                PlayCountEntity(id, maxOf(current.count, c.count), maxOf(current.lastTappedAt, c.lastTappedAt))
            }
        }
        database.playCountDao().upsertAll(merged.values.toList())
    }

    private suspend fun restoreListens(preview: BackupPreview, merge: Boolean) {
        val seen = HashSet<Pair<Long, Long>>()
        if (merge) database.listenDao().allOnce().mapTo(seen) { it.trackId to it.startedAt }
        val rows = ArrayList<ListenEntity>()
        for (l in preview.data.listens) {
            val id = preview.resolved[l.ref] ?: continue
            if (!seen.add(id to l.startedAt)) continue
            rows += ListenEntity(trackId = id, startedAt = l.startedAt, listenedMs = l.listenedMs, durationMs = l.durationMs, source = l.source)
        }
        database.listenDao().insertAll(rows)
    }

    /** Same exact name as an existing playlist: append the missing tracks and keep a pin; a new name: create it. */
    private suspend fun restorePlaylists(preview: BackupPreview, merge: Boolean) {
        val dao = database.playlistDao()
        val byName = HashMap<String, PlaylistEntity>()
        if (merge) for (p in dao.playlistsOnce()) byName.putIfAbsent(p.name, p)
        for (file in preview.data.playlists) {
            val trackIds = file.tracks.mapNotNull { preview.resolved[it] }.distinct()
            val existing = byName[file.name]
            if (existing == null) {
                val id = dao.insertPlaylist(PlaylistEntity(name = file.name, createdAt = file.createdAt, pinnedAt = file.pinnedAt))
                dao.insertPlaylistTracks(trackIds.mapIndexed { index, trackId -> PlaylistTrackEntity(id, trackId, index) })
                byName[file.name] = PlaylistEntity(id, file.name, file.createdAt, file.pinnedAt)
            } else {
                val current = dao.playlistTracksOnce(existing.id)
                val present = current.mapTo(HashSet()) { it.trackId }
                var next = (current.maxOfOrNull { it.position } ?: -1) + 1
                dao.insertPlaylistTracks(
                    trackIds.filter { it !in present }.map { PlaylistTrackEntity(existing.id, it, next++) },
                )
                if (existing.pinnedAt == null && file.pinnedAt != null) {
                    dao.setPlaylistPinnedAt(existing.id, file.pinnedAt)
                    byName[file.name] = existing.copy(pinnedAt = file.pinnedAt)
                }
            }
        }
    }
}
