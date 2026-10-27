package com.fadhli.sonata.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.theme.JetBrainsMono

/** Edge of a most-played tile (torn halftone art), with the title underneath. */
internal val MOST_PLAYED_TILE_SIZE = 104.dp

private val MostPlayedTitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
)

/**
 * The quick-access strip is hidden when there is nothing to show (no play data yet, or every
 * counted track has left the library) and while the favorites-only filter or a minimum rating
 * (i66-b) is on: the strip is not filtered, so showing it would contradict the filter.
 */
internal fun showsMostPlayedRow(mostPlayed: List<Track>, favoritesOnly: Boolean, minRating: Int?): Boolean =
    mostPlayed.isNotEmpty() && !favoritesOnly && minRating == null

/**
 * A horizontal strip at the top of the Tracks tab: a "most played" [SectionHeader], then up to 10
 * square torn art tiles, each with a one-line title. [onTrackClick] gets the tile's index in
 * [tracks]; the caller plays [tracks] as the queue from there.
 */
@Composable
internal fun MostPlayedRow(
    tracks: List<Track>,
    onTrackClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionHeader(text = stringResource(R.string.library_most_played_label))
        LazyRow(
            contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(items = tracks, key = { _, track -> track.id }) { index, track ->
                MostPlayedTile(track = track, onClick = { onTrackClick(index) })
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MostPlayedTile(track: Track, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(MOST_PLAYED_TILE_SIZE)
            // Press stamp, not a ripple: a rectangular ripple would show over the torn corners.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        AlbumArt(
            contentUri = track.contentUri,
            shapeKey = track.id,
            cellSize = cellSizeForTile(MOST_PLAYED_TILE_SIZE),
            contentDescription = null,
            modifier = Modifier.size(MOST_PLAYED_TILE_SIZE),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.title,
            style = MostPlayedTitleStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
