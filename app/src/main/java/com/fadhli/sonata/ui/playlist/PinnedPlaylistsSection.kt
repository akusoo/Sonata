package com.fadhli.sonata.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.common.HalftonePlaceholder
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/** Test tag on the pinned tiles' row, so a test can tell a tile's controls from the list rows'. */
internal const val PINNED_SECTION_TAG = "pinned-tiles"

/** Edge of a pinned tile. Square: every gap to a neighbour is `padding`/arrangement, outside this. */
private val PINNED_TILE_SIZE = 112.dp

/**
 * The tile's halftone cell, in true tile dp: the rows' 4.5dp at 48dp scaled to
 * this tile, so it is the same coarse print (~10.7 dots across), not a finer one.
 */
private val PINNED_TILE_CELL = cellSizeForTile(PINNED_TILE_SIZE)

/** How far down and right the fainter tile behind the front one sits. */
private val PINNED_BACK_OFFSET = 8.dp

/** Alpha of the tile behind: fainter than the front, still legibly a second print. */
internal const val PINNED_BACK_ALPHA = 0.45f

internal val TAPE_WIDTH = 44.dp
internal val TAPE_HEIGHT = 14.dp

/** Half the tape hangs above the tile's top edge. */
private val TAPE_OVERHANG = TAPE_HEIGHT / 2

internal const val TAPE_ROTATION_DEGREES = -6f

/**
 * Extra room above the tape: tilting a 44x14dp strip by 6 degrees lifts its
 * high end ~2.3dp above its own box, and the row clips to its bounds.
 */
internal val TAPE_TILT_HEADROOM = 3.dp

/** Where the front tile's top edge sits in the stack: below the headroom and the tape's overhang. */
internal val TILE_TOP = TAPE_TILT_HEADROOM + TAPE_OVERHANG

/** Tape is the decorative accent (the shock accent), never text or an icon, at ~62%. */
internal const val TAPE_ALPHA = 0.62f

/**
 * The pinned playlists: a "pinned" header over a horizontally scrolling row of
 * [PinnedPlaylistTile]s, in [pinned]'s order (most recently pinned first). The
 * caller omits this entirely when nothing is pinned — there is no empty state.
 */
@Composable
internal fun PinnedPlaylistsSection(
    pinned: List<PlaylistEntity>,
    onPlaylistClick: (playlistId: Long) -> Unit,
    onUnpinClick: (playlistId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.playlist_pinned_header),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(start = SCREEN_SIDE_PADDING, end = SCREEN_SIDE_PADDING, top = 8.dp, bottom = 12.dp)
                .semantics { heading() },
        )
        // Lazy keys anchor the first visible tile, so a playlist pinned while the
        // row is scrolled would appear off-screen to the left (newest is first).
        // Bring the row back to the start when a NEW newest pin appears. Not on
        // first composition: the row's scroll position is saved and restored
        // (back from a playlist, the section scrolled out of the list and back),
        // and an unconditional scroll here would throw that away — so the newest
        // id already seen is saved along with it.
        val rowState = rememberLazyListState()
        val newestPinnedId = pinned.firstOrNull()?.id
        var seenNewestId by rememberSaveable { mutableStateOf(newestPinnedId) }
        LaunchedEffect(newestPinnedId) {
            if (newestPinnedId != seenNewestId) {
                seenNewestId = newestPinnedId
                rowState.animateScrollToItem(0)
            }
        }
        LazyRow(
            state = rowState,
            modifier = Modifier.testTag(PINNED_SECTION_TAG),
            contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = pinned, key = { it.id }) { playlist ->
                PinnedPlaylistTile(
                    playlist = playlist,
                    onClick = { onPlaylistClick(playlist.id) },
                    onUnpinClick = { onUnpinClick(playlist.id) },
                )
            }
        }
    }
}

/**
 * One pinned playlist: a halftone placeholder tile (v1 shows no track art) with
 * a second, fainter one offset behind it and a small rotated tape strip on top,
 * then the name (two lines, ellipsized) and an `unpin` button.
 *
 * The tile and the name are ONE clickable that opens the playlist — one
 * TalkBack stop, read as the playlist name — and `unpin` sits beside it as its
 * own stop. The back tile and the tape are plain drawing with no semantics, so
 * TalkBack never sees them.
 *
 * Nothing here is clipped: the torn shapes are drawn (see [HalftonePlaceholder]),
 * and the tape is a rotated rectangle, so no path clip runs per tile. The back
 * tile uses another shape (`id + 1`) so the two prints don't line up.
 */
@Composable
private fun PinnedPlaylistTile(
    playlist: PlaylistEntity,
    onClick: () -> Unit,
    onUnpinClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unpinDescription = stringResource(R.string.playlist_unpin_content_description, playlist.name)
    Column(modifier = modifier.width(PINNED_TILE_SIZE + PINNED_BACK_OFFSET)) {
        Column(modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
            Box(
                modifier = Modifier.size(
                    width = PINNED_TILE_SIZE + PINNED_BACK_OFFSET,
                    height = TILE_TOP + PINNED_TILE_SIZE + PINNED_BACK_OFFSET,
                ),
            ) {
                HalftonePlaceholder(
                    cellSize = PINNED_TILE_CELL,
                    shapeKey = playlist.id + 1,
                    modifier = Modifier
                        .offset(x = PINNED_BACK_OFFSET, y = TILE_TOP + PINNED_BACK_OFFSET)
                        .size(PINNED_TILE_SIZE)
                        .alpha(PINNED_BACK_ALPHA),
                )
                HalftonePlaceholder(
                    cellSize = PINNED_TILE_CELL,
                    shapeKey = playlist.id,
                    modifier = Modifier
                        .offset(y = TILE_TOP)
                        .size(PINNED_TILE_SIZE),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (PINNED_TILE_SIZE - TAPE_WIDTH) / 2, y = TAPE_TILT_HEADROOM)
                        .size(width = TAPE_WIDTH, height = TAPE_HEIGHT)
                        .graphicsLayer { rotationZ = TAPE_ROTATION_DEGREES }
                        .background(LocalSonataExtraColors.current.shock.copy(alpha = TAPE_ALPHA)),
                )
            }
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                // Always two lines tall, so every tile's `unpin` sits at the same height.
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        UnderlineButton(
            text = stringResource(R.string.playlist_unpin),
            onClick = onUnpinClick,
            style = UnderlineButtonStyle.Active,
            modifier = Modifier
                // The button pads its label by 8dp; pull it back so the label lines up with the
                // tile edge. Its left 8dp then sits outside this Column, and it is still
                // tappable there (theLeftEdgeOfTheTileUnpinButtonStillHitsIt).
                .offset(x = (-8).dp)
                .semantics { contentDescription = unpinDescription },
        )
    }
}
