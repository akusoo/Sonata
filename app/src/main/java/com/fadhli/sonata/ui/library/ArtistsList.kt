package com.fadhli.sonata.ui.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.JetBrainsMono

/** Halftone cell of an artist avatar: the board's explicit 5dp. */
private val ARTIST_AVATAR_CELL = 5.dp

private val ArtistNameStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
)

private val ArtistCountsStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

/**
 * The Artists tab: one ledger row per artist with a round 48dp avatar, the
 * name, and "N albums · M tracks". [onArtistClick] is a no-op until the
 * artist detail screen (3c-5a) supplies it.
 */
@Composable
fun ArtistsList(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        itemsIndexed(items = artists, key = { _, artist -> artist.id }) { index, artist ->
            ArtistLedgerRow(
                artist = artist,
                showDivider = showsDividerAfter(index, artists.size),
                onClick = { onArtistClick(artist) },
            )
        }
    }
}

/**
 * One artist ledger row: round 48dp avatar, the name, and "N albums · M tracks".
 * Shared with grouped Search so an artist looks the same wherever it is found.
 */
@Composable
internal fun ArtistLedgerRow(
    artist: Artist,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val secondary = stringResource(
        R.string.library_artist_secondary,
        pluralStringResource(R.plurals.library_artist_album_count, artist.albumCount, artist.albumCount),
        pluralStringResource(R.plurals.library_artist_track_count, artist.trackCount, artist.trackCount),
    )
    LedgerRow(
        title = artist.name,
        secondary = secondary,
        titleStyle = ArtistNameStyle,
        secondaryStyle = ArtistCountsStyle,
        onClick = onClick,
        showDivider = showDivider,
        modifier = modifier,
        leading = {
            // A plain circular clip on a circular element (the one deliberate exception to
            // "never clip"; torn corners baked into the bitmap are simply cropped away).
            AlbumArt(
                contentUri = artist.representativeTrackUri,
                shapeKey = artist.id,
                cellSize = ARTIST_AVATAR_CELL,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
            )
        },
    )
}
