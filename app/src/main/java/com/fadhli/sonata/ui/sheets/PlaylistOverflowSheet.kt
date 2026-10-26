package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.icons.SonataIcons

/**
 * SHEET / PLAYLIST OVERFLOW: play, shuffle, rename, pin/unpin and delete for one playlist, replacing the row's
 * `DropdownMenu` and its inline pin button. [tracks] (in order; null until loaded) only feeds the header's
 * collage and its `N tracks · Hh Mm` line. `rename` and `delete` only report the choice: the caller opens the
 * existing rename and delete dialogs. `export .m3u` (i55-b) reports too: the caller asks the view model for the
 * save picker. Every action closes the sheet first ([onDismiss]).
 */
@Composable
fun PlaylistOverflowSheet(
    playlist: PlaylistEntity,
    tracks: List<Track>?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    fun act(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    val pinned = playlist.pinnedAt != null
    // Blank until the tracks have loaded, instead of a wrong "0 tracks · 0m".
    val meta = if (tracks == null) {
        ""
    } else {
        stringResource(
            R.string.playlist_detail_meta,
            pluralStringResource(R.plurals.playlist_detail_track_count, tracks.size, tracks.size),
            formatHoursMinutes(tracks.sumOf { it.durationMs }),
        )
    }
    val first = tracks?.firstOrNull()
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetHeader(
            title = playlist.name,
            subtitle = meta,
            art = { StackedTile(contentUri = first?.contentUri, shapeKey = first?.id ?: playlist.id, size = 40.dp) },
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_playlist_play),
            icon = SonataIcons.Play,
            onClick = act(onPlay),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_playlist_shuffle),
            icon = SonataIcons.Shuffle,
            onClick = act(onShuffle),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_playlist_rename),
            icon = SonataIcons.Pencil,
            onClick = act(onRename),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(if (pinned) R.string.sheet_playlist_unpin else R.string.sheet_playlist_pin),
            icon = SonataIcons.Pin,
            onClick = act(onTogglePin),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_playlist_export),
            icon = SonataIcons.Export,
            onClick = act(onExport),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_playlist_delete),
            icon = SonataIcons.Trash,
            // The destructive row: label and icon in accentStrong.
            tint = MaterialTheme.colorScheme.primary,
            onClick = act(onDelete),
            showDivider = false,
            // Names what it deletes, so the destructive row reads clearly to TalkBack.
            description = stringResource(R.string.sheet_playlist_delete_content_description, playlist.name),
        )
        Spacer(Modifier.height(8.dp))
    }
}
