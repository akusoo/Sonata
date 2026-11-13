package com.fadhli.sonata.ui.common

import android.content.ContentUris
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fadhli.sonata.data.online.OnlineQueueAlbum
import com.fadhli.sonata.data.online.onlineArtCacheKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Where an art request may fall back to online art: the album to ask the queue for, and its cached file once FOUND. */
data class OnlineArtTarget(val album: OnlineQueueAlbum, val file: File?, val cacheKey: String?)

/**
 * What album tiles read to decide, per track, whether online art applies (i116-b). One instance for the app, provided
 * through [LocalOnlineArtTiles]; with no instance (previews, screenshot tests) every tile is embedded-art only.
 *
 * It holds ONE immutable snapshot in Compose state, replaced from a background collector: switch, track -> album
 * index, FOUND albums with their files, and the clear-data epoch. [targetFor] is a map lookup, so reading it in a tile
 * costs nothing per frame. While the switch is off the collector builds nothing: [snapshot] is null, the flow
 * providers are not called (no Room, no library read), and every tile gets a plain model, at once.
 */
@Stable
class OnlineArtTiles(
    scope: CoroutineScope,
    switchOn: Flow<Boolean>,
    private val albumIndex: () -> Flow<Map<Long, OnlineQueueAlbum>>,
    private val found: () -> Flow<Map<String, File>>,
    private val epoch: () -> Flow<Int>,
) {
    private class Snapshot(
        val index: Map<Long, OnlineQueueAlbum>,
        val found: Map<String, File>,
        val epoch: Int,
    )

    private var snapshot by mutableStateOf<Snapshot?>(null)

    init {
        scope.launch {
            switchOn.distinctUntilChanged().collectLatest { on ->
                if (!on) {
                    snapshot = null
                    return@collectLatest
                }
                combine(albumIndex(), found(), epoch()) { index, files, e -> Snapshot(index, files, e) }
                    .collect { snapshot = it }
            }
        }
    }

    /** The model for [contentUri]'s art request. Plain (embedded only) unless the switch is on and the album is known. */
    fun modelFor(contentUri: Uri): AlbumArtModel {
        val current = snapshot ?: return AlbumArtModel(contentUri)
        val trackId = contentUri.lastPathSegment?.toLongOrNull() ?: return AlbumArtModel(contentUri)
        val album = current.index[trackId] ?: return AlbumArtModel(contentUri)
        val file = current.found[album.key]
        val key = if (file != null) onlineArtCacheKey(switchOn = true, albumKey = album.key, cacheEpoch = current.epoch) else null
        return AlbumArtModel(contentUri, OnlineArtTarget(album, file, key))
    }
}

val LocalOnlineArtTiles = compositionLocalOf<OnlineArtTiles?> { null }
