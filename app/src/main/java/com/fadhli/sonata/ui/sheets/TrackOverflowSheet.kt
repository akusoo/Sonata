package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.cellSizeForTile

private val HEADER_ART = 40.dp

/**
 * SHEET / TRACK OVERFLOW: the seven things you can do with a track, replacing the row's `DropdownMenu` and
 * inline heart. Every action closes the sheet first ([onDismiss]) and then runs, so a navigation or another
 * sheet never opens underneath this one. Favorite / unfavorite flips on [isFavorite].
 */
@Composable
fun TrackOverflowSheet(
    track: Track,
    isFavorite: Boolean,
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
        SheetActionRow(
            label = stringResource(R.string.sheet_track_play_next),
            icon = Icons.Outlined.SkipNext,
            onClick = act(onPlayNext),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_add_to_queue),
            icon = Icons.AutoMirrored.Outlined.QueueMusic,
            onClick = act(onAddToQueue),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_add_to_playlist),
            icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
            onClick = act(onAddToPlaylist),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(
                if (isFavorite) R.string.sheet_track_unfavorite else R.string.sheet_track_favorite,
            ),
            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            // accentStrong when favorited, muted outline when not; the label stays ink.
            iconTint = if (isFavorite) colors.primary else colors.onSurfaceVariant,
            onClick = act(onToggleFavorite),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_go_to_album),
            icon = Icons.Outlined.Album,
            onClick = act(onGoToAlbum),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_go_to_artist),
            icon = Icons.Outlined.Person,
            onClick = act(onGoToArtist),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_track_info),
            icon = Icons.Outlined.Info,
            onClick = act(onTrackInfo),
            showDivider = false,
        )
        Spacer(Modifier.height(8.dp))
    }
}
