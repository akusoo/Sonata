package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.RatingStars
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.icons.SonataIcons

private val HEADER_ART = 40.dp

/** The rating row's label sits where the action labels do: past the 18dp icon column and its 14dp gap. */
private val RATING_LABEL_INDENT = 32.dp

/**
 * SHEET / TRACK OVERFLOW: the seven things you can do with a track, replacing the row's `DropdownMenu` and
 * inline heart. Every action closes the sheet first ([onDismiss]) and then runs, so a navigation or another
 * sheet never opens underneath this one. Favorite / unfavorite flips on [isFavorite].
 *
 * The rating row (i66-a) sits under the header, above the actions. A star tap calls [onRate] and does NOT
 * close the sheet: rating is not an action that leaves the sheet.
 */
@Composable
fun TrackOverflowSheet(
    track: Track,
    isFavorite: Boolean,
    rating: Int?,
    onRate: (star: Int) -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onTrackInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    fun act(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    val colors = MaterialTheme.colorScheme
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetHeader(
            title = track.title,
            subtitle = track.artist,
            art = {
                AlbumArt(
                    contentUri = track.contentUri,
                    shapeKey = track.id,
                    cellSize = cellSizeForTile(HEADER_ART),
                    contentDescription = null,
                    modifier = Modifier.size(HEADER_ART),
                )
            },
        )
        RatingStars(
            rating = rating,
            onRate = onRate,
            labelIndent = RATING_LABEL_INDENT,
            modifier = Modifier.dashedDividerBelow(colors.onBackground.copy(alpha = DIVIDER_ALPHA), show = true),
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_play_next),
            icon = SonataIcons.SkipNext,
            onClick = act(onPlayNext),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_add_to_queue),
            icon = SonataIcons.Queue,
            onClick = act(onAddToQueue),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_add_to_playlist),
            icon = SonataIcons.Plus,
            onClick = act(onAddToPlaylist),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(
                if (isFavorite) R.string.sheet_track_unfavorite else R.string.sheet_track_favorite,
            ),
            icon = if (isFavorite) SonataIcons.HeartFilled else SonataIcons.HeartOutline,
            // accentStrong when favorited, muted outline when not; the label stays ink.
            iconTint = if (isFavorite) colors.primary else colors.onSurfaceVariant,
            onClick = act(onToggleFavorite),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_go_to_album),
            icon = SonataIcons.Album,
            onClick = act(onGoToAlbum),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_go_to_artist),
            icon = SonataIcons.Artist,
            onClick = act(onGoToArtist),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_info),
            icon = SonataIcons.Info,
            onClick = act(onTrackInfo),
            showDivider = false,
        )
        Spacer(Modifier.height(8.dp))
    }
}
