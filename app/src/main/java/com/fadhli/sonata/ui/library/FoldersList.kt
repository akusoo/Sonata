package com.fadhli.sonata.ui.library

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.StartEllipsisText
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.JetBrainsMono

private val FolderNameStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
)

private val FolderPathStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

/**
 * The Folders tab (i54-b): a flat list, one ledger row per folder that directly holds songs. The title is the
 * folder name ("storage root" for the root), the second line is the parent path (dimmed, ellipsized at the
 * START so the end of the path stays visible) and the track count, which never gets cut. The leading icon is
 * the feather folder, not art. Keys are the folder ids, never the index.
 */
@Composable
fun FoldersList(
    folders: List<Folder>,
    onFolderClick: (Folder) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        itemsIndexed(items = folders, key = { _, folder -> folder.id }) { index, folder ->
            FolderLedgerRow(
                folder = folder,
                showDivider = showsDividerAfter(index, folders.size),
                onClick = { onFolderClick(folder) },
            )
        }
    }
}

@Composable
private fun FolderLedgerRow(
    folder: Folder,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = folder.name.ifEmpty { stringResource(R.string.library_folder_storage_root) }
    // A top-level folder's parent is the storage root, shown as "/".
    val parent = folder.parentPath.ifEmpty { "/" }
    val count = pluralStringResource(R.plurals.detail_track_count, folder.trackCount, folder.trackCount)
    LedgerRow(
        title = title,
        onClick = onClick,
        showDivider = showDivider,
        titleStyle = FolderNameStyle,
        leading = {
            Icon(
                imageVector = SonataIcons.Folder,
                contentDescription = null,
                tint = colors.onBackground,
                modifier = Modifier.size(24.dp),
            )
        },
        secondaryContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StartEllipsisText(
                    text = parent,
                    style = FolderPathStyle,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = count,
                    style = FolderPathStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
    )
}
