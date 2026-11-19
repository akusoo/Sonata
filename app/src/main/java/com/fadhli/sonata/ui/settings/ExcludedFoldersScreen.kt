package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.sheets.BracketToggle
import com.fadhli.sonata.ui.sheets.dashedDividerBelow
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.ui.theme.SonataTheme

/** The minimum touch target of a folder row (Concept C: 48dp). */
private val ROW_MIN_HEIGHT = 48.dp

private val FolderNameStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

/**
 * The Excluded folders screen (i50-b), reached from Settings. One row per folder that holds music (plus a saved
 * exclusion with no songs left): a `[×]` / `[ ]` checkbox, the folder path and its song count. Checked = excluded.
 * Each tap saves at once through [onFolderExcludedChange]. The storage root is listed but has no checkbox to act on.
 *
 * Stateless: it draws [state]. [ExcludedFoldersUiState.Loading] draws nothing under the header (the library has not
 * answered yet); an empty library draws an empty-state line.
 */
@Composable
fun ExcludedFoldersScreen(
    state: ExcludedFoldersUiState,
    onFolderExcludedChange: (folder: String, excluded: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            ExcludedFoldersUiState.Loading -> Unit
            is ExcludedFoldersUiState.Loaded -> if (state.folders.isEmpty()) {
                EmptyState(
                    icon = SonataIcons.FolderOff,
                    title = stringResource(R.string.excluded_folders_empty_title),
                    body = stringResource(R.string.excluded_folders_empty_body),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = state.folders,
                        // The folder key is unique within the list and survives reloads: never the position.
                        key = { _, row -> row.folder },
                    ) { index, row ->
                        ExcludedFolderRowItem(
                            row = row,
                            showDivider = showsDividerAfter(index, state.folders.size),
                            onToggle = { excluded -> onFolderExcludedChange(row.folder, excluded) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExcludedFolderRowItem(
    row: ExcludedFolderRow,
    showDivider: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val name = if (row.folder.isEmpty()) stringResource(R.string.excluded_folders_root) else row.folder
    val count = pluralStringResource(R.plurals.excluded_folders_song_count, row.songCount, row.songCount)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .dashedDividerBelow(MaterialTheme.colorScheme.onBackground.copy(alpha = DIVIDER_ALPHA), showDivider)
            .heightIn(min = ROW_MIN_HEIGHT)
            // The whole row is the checkbox: TalkBack reads the path, the count, then checked / not checked.
            .toggleable(
                value = row.isExcluded,
                enabled = row.canExclude,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Checkbox,
                onValueChange = onToggle,
            )
            // A row that cannot be excluded (the storage root) is dimmed, so its box does not read as a control.
            .alpha(if (row.canExclude) 1f else UNEXCLUDABLE_ALPHA)
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BracketToggle(checked = row.isExcluded)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = FolderNameStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count,
                style = SonataData,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private const val DIVIDER_ALPHA = 0.28f
private const val UNEXCLUDABLE_ALPHA = 0.5f

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun ExcludedFoldersScreenPreview() {
    SonataTheme {
        ExcludedFoldersScreen(
            state = ExcludedFoldersUiState.Loaded(
                folders = listOf(
                    ExcludedFolderRow(folder = "", songCount = 2, isExcluded = false, canExclude = false),
                    ExcludedFolderRow(folder = "Music/Rec/", songCount = 14, isExcluded = true, canExclude = true),
                    ExcludedFolderRow(folder = "Podcasts/", songCount = 3, isExcluded = false, canExclude = true),
                ),
            ),
            onFolderExcludedChange = { _, _ -> },
        )
    }
}
