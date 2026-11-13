package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.icons.SonataIcons

private val HEADER_ART = 40.dp

/**
 * SHEET / ALBUM OVERFLOW (i116-c): the album's `more` actions, the two cover actions. The screen offers the sheet only
 * while Online sources is on and the album has no art of its own. Every action closes the sheet first ([onDismiss]).
 * Neither row is destructive: a removed cover comes back through "change cover".
 */
@Composable
fun AlbumOverflowSheet(
    album: Album,
    onChangeCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onDismiss: () -> Unit,
) {
    fun act(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetHeader(
            title = album.title,
            subtitle = album.artist,
            art = {
                AlbumArt(
                    contentUri = album.representativeTrackUri,
                    shapeKey = album.id,
                    cellSize = cellSizeForTile(HEADER_ART),
                    contentDescription = null,
                    modifier = Modifier.size(HEADER_ART),
                )
            },
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_album_change_cover),
            icon = SonataIcons.Pencil,
            onClick = act(onChangeCover),
            showDivider = true,
        )
        SheetActionRow(
            label = stringResource(R.string.sheet_album_remove_online_cover),
            icon = SonataIcons.Clear,
            onClick = act(onRemoveCover),
            showDivider = false,
        )
        Spacer(Modifier.height(8.dp))
    }
}
