package com.fadhli.sonata.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.theme.JetBrainsMono

/** Album tile size on the board (140 x 140dp), shrunk only on a screen too narrow for two of them. */
internal val ALBUM_TILE_SIZE = 140.dp

/** Vertical drop of the right column against the left (the plan gives 12 to 14dp; 13dp is the midpoint). */
internal val ALBUM_RIGHT_COLUMN_OFFSET = 13.dp

/** Halftone cell of an album tile: the board's explicit 9dp, not `cellSizeForTile(140.dp)` (which would derive ~13dp). */
internal val ALBUM_TILE_CELL = 9.dp

private const val GRID_COLUMNS = 2
private val MIN_TILE_GAP = 12.dp
// 11dp + the 13dp right-column drop = 24dp of air between tiles in either column: the drop adds to
// every row's height, so the spacing is not the whole gap.
private val ROW_SPACING = 11.dp

private val AlbumTitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

private val AlbumArtistStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.sp,
)

/**
 * The Albums tab: a "broken" two-column grid of 140dp tiles with the right
 * column dropped 13dp. The two outer margins are both [SCREEN_SIDE_PADDING]
 * (an earlier build had a lopsided margin): each column cell is half the
 * width inside the margins, the left tile hugs the left edge of its cell and
 * the right tile the right edge of its cell, so on a 390dp screen the tiles
 * sit at x = 22 and x = 228 with a 66dp gap between them.
 *
 * Tiles are drawn torn (baked into the bitmap), never clipped. [onAlbumClick]
 * is a no-op until the album detail screen (3c-5a) supplies it.
 */
@Composable
fun AlbumsGrid(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Narrow screens: shrink the tile rather than let the tiles touch or the margins change.
        val tileSize = minOf(ALBUM_TILE_SIZE, (maxWidth - SCREEN_SIDE_PADDING * 2 - MIN_TILE_GAP * (GRID_COLUMNS - 1)) / GRID_COLUMNS)
        LazyVerticalGrid(
            columns = GridCells.Fixed(GRID_COLUMNS),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ROW_SPACING),
        ) {
            itemsIndexed(items = albums, key = { _, album -> album.id }) { index, album ->
                val isRight = isRightColumnTile(index, GRID_COLUMNS)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (isRight) ALBUM_RIGHT_COLUMN_OFFSET else 0.dp),
                    contentAlignment = if (isRight) Alignment.TopEnd else Alignment.TopStart,
                ) {
                    AlbumTile(album = album, tileSize = tileSize, onClick = { onAlbumClick(album) })
                }
            }
        }
    }
}

@Composable
private fun AlbumTile(
    album: Album,
    tileSize: Dp,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(tileSize)
            // The press stamp (M-09), not a ripple: a rectangular ripple would show over the torn corners.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        AlbumArt(
            // The representative track's URI: the legacy albumArtUri is unreliable (see Track.kt).
            contentUri = album.representativeTrackUri,
            shapeKey = album.id,
            cellSize = ALBUM_TILE_CELL,
            contentDescription = null,
            modifier = Modifier.size(tileSize),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = album.title,
            style = AlbumTitleStyle,
            color = colors.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = album.artist,
            style = AlbumArtistStyle,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
