package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.db.OnlineAlbumArtDao
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.db.OnlineGenreDao
import com.fadhli.sonata.data.db.OnlineGenreEntity
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class FakeOnlineAlbumArtDao : OnlineAlbumArtDao {
    private val rows = MutableStateFlow<Map<String, OnlineAlbumArtEntity>>(emptyMap())
    override suspend fun upsert(row: OnlineAlbumArtEntity) { rows.value = rows.value + (row.albumKey to row) }
    override suspend fun get(albumKey: String) = rows.value[albumKey]
    override suspend fun allOnce() = rows.value.values.toList()
    override fun all(): Flow<List<OnlineAlbumArtEntity>> = rows.map { it.values.toList() }
    override suspend fun deleteAll() { rows.value = emptyMap() }
    override suspend fun deleteFetched() { rows.value = rows.value.filterValues { it.status == "REMOVED" } }
    override suspend fun deleteRemoved() { rows.value = rows.value.filterValues { it.status != "REMOVED" } }
}

/** In-memory [OnlineGenreDao] (i117-a). Keyed by the row's `key`, like the real primary key. */
internal class FakeOnlineGenreDao : OnlineGenreDao {
    private val rows = MutableStateFlow<Map<String, OnlineGenreEntity>>(emptyMap())
    override suspend fun upsert(row: OnlineGenreEntity) { rows.value = rows.value + (row.key to row) }
    override suspend fun get(key: String) = rows.value[key]
    override suspend fun allOnce() = rows.value.values.toList()
    override fun all(): Flow<List<OnlineGenreEntity>> = rows.map { it.values.toList() }
    override suspend fun deleteAll() { rows.value = emptyMap() }
}

/** Scripted [OnlineArtApi]: records every call, never touches the network. */
internal class FakeOnlineArtApi(
    var search: List<MusicBrainzRelease>? = emptyList(),
    var front: (String) -> Boolean? = { true },
    var download: Boolean = true,
) : OnlineArtApi {
    val searches = mutableListOf<Pair<String, String>>()
    val lookups = mutableListOf<String>()
    val downloads = mutableListOf<String>()
    var onDownload: (File) -> Unit = {}
    val requestCount get() = searches.size + lookups.size + downloads.size

    override suspend fun searchReleases(albumTitle: String, albumArtist: String): List<MusicBrainzRelease>? {
        searches += albumTitle to albumArtist
        return search
    }

    override suspend fun frontArtFlag(releaseId: String): Boolean? {
        lookups += releaseId
        return front(releaseId)
    }

    override suspend fun downloadFront500(releaseId: String, target: File): Boolean {
        downloads += releaseId
        if (!download) return false
        target.parentFile?.mkdirs()
        target.writeBytes(byteArrayOf(1, 2, 3))
        onDownload(target)
        return true
    }
}
