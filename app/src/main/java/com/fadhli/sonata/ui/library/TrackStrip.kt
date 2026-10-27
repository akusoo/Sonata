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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.theme.JetBrainsMono

/** Edge of a quick-access tile (torn halftone art), with the title underneath. */
internal val TRACK_STRIP_TILE_SIZE = 104.dp

private val TrackStripTitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
)

/**
 * A horizontal strip of square torn art tiles under a [SectionHeader] titled [title]: the shared look of the
 * "most played" and "on this day" strips on the Tracks tab. [onTrackClick] gets the tile's index in [tracks]; the
 * caller plays [tracks] as the queue from there.
 *
 * [tileDescription], when set, is what TalkBack reads for a tile instead of its title alone.
 */
@Composable
internal fun TrackStrip(
    title: String,
    tracks: List<Track>,
    onTrackClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    tileDescription: ((Track) -> String)? = null,
) {
    Column(modifier = modifier) {
        SectionHeader(text = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(items = tracks, key = { _, track -> track.id }) { index, track ->
                TrackStripTile(
                    track = track,
                    description = tileDescription?.invoke(track),
                    onClick = { onTrackClick(index) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TrackStripTile(track: Track, description: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(TRACK_STRIP_TILE_SIZE)
            // Press stamp, not a ripple: a rectangular ripple would show over the torn corners.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { if (description != null) contentDescription = description },
    ) {
        AlbumArt(
            contentUri = track.contentUri,
            shapeKey = track.id,
            cellSize = cellSizeForTile(TRACK_STRIP_TILE_SIZE),
            contentDescription = null,
            modifier = Modifier.size(TRACK_STRIP_TILE_SIZE),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.title,
            style = TrackStripTitleStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
