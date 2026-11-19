package com.fadhli.sonata.ui.common

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/**
 * Album art tile for a track: a coloured halftone of the cover — one dot per
 * cell in that cell's average colour, on paper (or the constant-ink halftone
 * placeholder when there is none) — with torn corners, with caching and
 * the [AlbumArtFetcher] fallback chain (see its kdoc) applied for free. Every
 * call site — track rows, Now Playing, the mini-player, the queue — goes
 * through this rather than wiring Coil to [contentUri] directly, so they all
 * get the same fallback behavior, the same look, and share Coil's
 * memory/disk cache.
 *
 * [cellSize] is the halftone grid cell and is a required per-call-site
 * parameter on purpose: a cell tuned for a 240dp tile turns a 48dp row
 * thumbnail into mush, so each site picks (and documents) its own — there is
 * no default to quietly fall back to. The placeholder and the real-art
 * transformation share it, so a tile keeps the same dot grid whether or not
 * its art has loaded. [shapeKey] is the track's stable id (MediaStore id) and
 * picks its torn shape ([tornShapeIndex]); it must not be a list position.
 * [placeholderDotColor] tints only the no-art dots (the queue uses it to mark
 * the current track); [Color.Unspecified] is the theme ink.
 *
 * The placeholder is drawn underneath the async image and stays visible
 * through Coil's whole request lifecycle (loading, and permanently if art
 * never resolves) rather than being swapped out on success/error — Coil
 * renders nothing for a null/failed result, so the placeholder just shows
 * through. Deliberately [AsyncImage] rather than `SubcomposeAsyncImage`:
 * the latter subcomposes per item, and every current call site is either
 * inside a `LazyColumn` row or repeated per queue item (see the
 * `coil-compose` skill's scroll-jank guardrail). The halftone pass is a Coil
 * `Transformation` ([HalftoneTransformation]): it runs once per decode off
 * the main thread and the result is memory-cached with the cell size, paper,
 * shape and dot band in its key, so it is not a per-frame filter.
 *
 * The torn shape is drawn, not clipped: the placeholder fills the polygon and
 * the transformation bakes it into the bitmap's transparent corners. A
 * `Modifier.clip` here (the first version) cost ~6x the frame time scrolling a
 * Library list on the emulator (relative to baseline). Because nothing clips, a `graphicsLayer` rotation a
 * caller puts in [modifier] (Now Playing's wobble) simply rotates the tile.
 *
 * Online sources (i116-b): when the switch is on and the track has no embedded art, the fetcher falls back to the
 * album's cached online image (same [HalftoneTransformation], same torn shape) and asks the queue for it if it is not
 * cached yet. The tile learns of an arriving image through [OnlineArtTiles] (one background-updated snapshot), never
 * per frame; the online bitmap has its own memory-cache key (see [AlbumArtKeyer]).
 *
 * Sizing comes from [modifier] — pass an explicit `.size(...)` on the tile
 * itself (put any gap to a neighbour *outside* it, as `padding` before
 * `size`, so the tile stays square). Coil infers the target decode size from
 * the resulting layout constraints, so a list-row-scale request never decodes
 * (or asks [AlbumArtFetcher] for) a full-resolution bitmap.
 */
@Composable
fun AlbumArt(
    contentUri: Uri,
    shapeKey: Long,
    cellSize: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    placeholderDotColor: Color = Color.Unspecified,
) {
    val cellPx = with(LocalDensity.current) { cellSize.toPx() }
    // Halftone paper is the active theme's paper-2, so covers stay visible in dark (album art itself never changes).
    val paper = LocalSonataExtraColors.current.paper2.toArgb()
    val context = LocalPlatformContext.current
    // Remembered so a recomposing list row doesn't rebuild the request (and its
    // Transformation) every time; keyed on everything that changes the result.
    // Online art (i116-b): derivedStateOf, so a tile recomposes only when ITS model changes (its album's image arrived,
    // the switch flipped, a clear), not on every change elsewhere. No app-wide instance (previews, tests): embedded only.
    val tiles = LocalOnlineArtTiles.current
    val model by remember(tiles, contentUri) {
        derivedStateOf { tiles?.modelFor(contentUri) ?: AlbumArtModel(contentUri) }
    }
    val request = remember(context, model, cellPx, paper, shapeKey) {
        ImageRequest.Builder(context)
            .data(model)
            .transformations(HalftoneTransformation(cellPx, paper, tornShapeIndex(shapeKey)))
            .build()
    }

    Box(modifier = modifier) {
        HalftonePlaceholder(
            cellSize = cellSize,
            shapeKey = shapeKey,
            dotColor = placeholderDotColor,
            modifier = Modifier.fillMaxSize(),
        )
        AsyncImage(
            model = request,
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

/**
 * Halftone cell for 48dp tiles: the Library, Favorites and Search rows and the
 * mini-player. One shared value so every 48dp tile keeps the same dot pitch.
 *
 * Chosen on a 420dpi emulator against real covers, in true tile dp, as a
 * deliberately coarse colour print: 4.5dp gives ~10 dots across a 48dp tile.
 * Faces and bold covers still read; finer (2.75dp, ~17 across) was the first
 * build, and the spec's 5-6dp is where small tiles turn to mush.
 */
internal val ROW_ART_CELL = 4.5.dp

/** The tile size [ROW_ART_CELL] was tuned at. The row call sites pass 48.dp literally; keep them in step. */
internal val ROW_ART_TILE = 48.dp

/**
 * The halftone cell for a [tile]-dp art tile that keeps the row tiles' look:
 * [ROW_ART_CELL] scaled by tile size, so ~10.7 dots across at any size. For
 * a call site with its own small tile size (the pinned playlist tiles):
 * define one constant from this, in true tile dp, rather than picking a
 * number. Not for Now Playing, which is deliberately finer (8dp at 240dp).
 */
internal fun cellSizeForTile(tile: Dp): Dp = ROW_ART_CELL * (tile / ROW_ART_TILE)
