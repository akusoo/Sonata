package com.fadhli.sonata.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/** Gap between the two tile columns (the outer margins stay [SCREEN_SIDE_PADDING]). */
internal val ALBUM_COLUMN_GAP = 16.dp

/**
 * Halftone cell of an album tile, kept proportional to the tile: the board's 9dp cell at its 140dp
 * tile, so a tile that now fills its column shows the same number of dots (~15) as before.
 */
internal fun albumTileCell(tileSize: Dp): Dp = tileSize * (9f / 140f)

private const val GRID_COLUMNS = 2
private val ROW_SPACING = 20.dp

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
 * The Albums tab: a level two-column grid. Both outer margins are [SCREEN_SIDE_PADDING], the
 * columns are [ALBUM_COLUMN_GAP] apart, and each tile fills its column (on a 390dp screen:
 * 165dp tiles at x = 22 and x = 203), both columns top-aligned.
 *
 * Tiles are drawn torn (baked into the bitmap), never clipped.
 */
@Composable
fun AlbumsGrid(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val tileSize = albumTileSize(maxWidth, SCREEN_SIDE_PADDING, ALBUM_COLUMN_GAP, GRID_COLUMNS)
        LazyVerticalGrid(
            columns = GridCells.Fixed(GRID_COLUMNS),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(ALBUM_COLUMN_GAP),
            verticalArrangement = Arrangement.spacedBy(ROW_SPACING),
        ) {
            items(items = albums, key = { album -> album.id }) { album ->
                AlbumTile(album = album, tileSize = tileSize, onClick = { onAlbumClick(album) })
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
            cellSize = albumTileCell(tileSize),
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
