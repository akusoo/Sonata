package com.fadhli.sonata.ui.common

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.fadhli.sonata.playback.QueueItem

/**
 * Album art for a track, with caching and the [AlbumArtFetcher] fallback
 * chain (see its kdoc) applied for free. Every call site — track rows,
 * Now Playing, the mini-player, the queue — should go through this rather
 * than wiring Coil to [contentUri] directly, so they all get the same
 * fallback behavior and share Coil's memory/disk cache.
 *
 * [placeholder] is drawn underneath the async image and stays visible
 * through Coil's whole request lifecycle (loading, and permanently if art
 * never resolves) rather than being swapped out on success/error — Coil
 * renders nothing for a null/failed result, so the placeholder just shows
 * through. Deliberately [AsyncImage] rather than `SubcomposeAsyncImage`:
 * the latter subcomposes per item, and every current call site is either
 * inside a `LazyColumn` row or repeated per queue item (see the
 * `coil-compose` skill's scroll-jank guardrail).
 *
 * Sizing comes from [modifier] — pass an explicit `.size(...)`, as every
 * call site does. Coil infers the target decode size from the resulting
 * layout constraints, so a list-row-scale request never decodes (or asks
 * [AlbumArtFetcher] for) a full-resolution bitmap.
 */
@Composable
fun AlbumArt(
    contentUri: Uri,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    placeholder: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        placeholder()
        AsyncImage(
            model = ImageRequest.Builder(LocalPlatformContext.current)
                .data(AlbumArtModel(contentUri))
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/**
 * Reconstructs the MediaStore content URI for [QueueItem.trackId] so Now
 * Playing/mini-player/queue call sites can load art via [AlbumArt] —
 * [QueueItem] only carries the track's MediaStore id, not its content URI
 * (see the kdoc on [com.fadhli.sonata.playback.PlaybackUiState.queue]), but
 * that URI is always `EXTERNAL_CONTENT_URI` + row id, the same formula
 * `MediaLibraryRepository`'s `Cursor.toTrack()` uses when building
 * `Track.contentUri` in the first place.
 */
fun QueueItem.contentUriForArt(): Uri =
    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId)
