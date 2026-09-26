package com.fadhli.sonata.ui.playlist

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.UnderlineTextField
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.sheets.BracketToggle
import com.fadhli.sonata.ui.sheets.SHEET_ROW_HEIGHT
import com.fadhli.sonata.ui.sheets.SheetRule
import com.fadhli.sonata.ui.sheets.SheetTitle
import com.fadhli.sonata.ui.sheets.StackedTile
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val NameStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

private val CountStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.sp,
)

private val NewLinkStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

/**
 * SHEET / ADD TO PLAYLIST content (3c-3 restyle; the frame around it is
 * [com.fadhli.sonata.ui.sheets.BottomSheetFrame]). Stateless: state and intents come from the ViewModel.
 *
 * - Title `ADD TO LIST` and the 2dp rule, then `+ new playlist` in accentStrong (opens the create dialog).
 * - One row per playlist: a stacked tile, the name, its track count and a `[×]` / `[ ]` bracket toggle. Tapping the
 *   row toggles membership right away ([onToggle], as before); the whole row is one checkbox stop for TalkBack.
 * - `done` at the end just closes the sheet ([onDone]); it is not a commit.
 */
@Composable
fun AddToPlaylistSheetContent(
    state: AddToPlaylistUiState,
    onToggle: (playlistId: Long, playlistName: String) -> Unit,
    onCreateAndAdd: (name: String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SheetTitle(stringResource(R.string.sheet_add_to_list_title))
        SheetRule()

        when (state) {
            is AddToPlaylistUiState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                )
            }

            is AddToPlaylistUiState.Loaded -> {
                NewPlaylistLink(onCreateAndAdd = onCreateAndAdd)
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(items = state.playlists, key = { it.id }) { playlist ->
                        PlaylistToggleRow(
                            playlist = playlist,
                            trackCount = state.trackCounts[playlist.id] ?: 0,
                            checked = playlist.id in state.checkedPlaylistIds,
                            onToggle = { onToggle(playlist.id, playlist.name) },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                // UnderlineButton pads its label by 8dp; pull back so the text sits on the 22dp margin.
                .padding(horizontal = SCREEN_SIDE_PADDING - 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            UnderlineButton(
                text = stringResource(R.string.sheet_done),
                onClick = onDone,
                style = UnderlineButtonStyle.Neutral,
            )
        }
    }
}

/** The `+ new playlist` row in accentStrong: opens the create dialog, whose confirm creates the list and adds the track. */
@Composable
private fun NewPlaylistLink(onCreateAndAdd: (name: String) -> Unit) {
    val (showDialog, setShowDialog) = remember { mutableStateOf(false) }

    if (showDialog) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                onCreateAndAdd(name)
                setShowDialog(false)
            },
            onDismiss = { setShowDialog(false) },
        )
    }

    val description = stringResource(R.string.sheet_add_to_list_new_content_description)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_ROW_HEIGHT)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClick = { setShowDialog(true) },
            )
            .semantics { contentDescription = description }
            .padding(horizontal = SCREEN_SIDE_PADDING),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.sheet_add_to_list_new),
            style = NewLinkStyle,
            // accentStrong: a text label, so the contrast-safe accent.
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** One playlist row: a checkbox for TalkBack (name and count read together, then checked / not checked). */
@Composable
private fun PlaylistToggleRow(
    playlist: PlaylistEntity,
    trackCount: Int,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val count = pluralStringResource(R.plurals.playlist_detail_track_count, trackCount, trackCount)
    val description = stringResource(R.string.sheet_add_to_list_row_description, playlist.name, count)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_ROW_HEIGHT)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .semantics { contentDescription = description }
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackedTile(contentUri = null, shapeKey = playlist.id, size = 36.dp, modifier = Modifier.clearAndSetSemantics {})
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f).clearAndSetSemantics {}) {
            Text(
                text = playlist.name,
                style = NameStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count,
                style = CountStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(12.dp))
        BracketToggle(checked = checked)
    }
}

/**
 * Dialog for creating a new playlist. Reuses the same strings as the Playlists
 * list screen's create dialog.
 */
@Composable
private fun CreatePlaylistDialog(
    onConfirm: (name: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (name, setName) = remember { mutableStateOf("") }

    ConfirmationDialog(
        title = stringResource(R.string.playlist_create_dialog_title),
        dismissLabel = stringResource(R.string.playlist_dialog_cancel),
        confirmLabel = stringResource(R.string.playlist_create_confirm),
        onDismissRequest = onDismiss,
        onConfirm = {
            onConfirm(name)
        },
        confirmEnabled = name.isNotBlank(),
        modifier = modifier,
    ) {
        UnderlineTextField(
            value = name,
            onValueChange = setName,
            label = stringResource(R.string.playlist_name_label),
            placeholder = stringResource(R.string.playlist_name_placeholder),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AddToPlaylistSheetLoadingPreview() {
    SonataTheme {
        AddToPlaylistSheetContent(
            state = AddToPlaylistUiState.Loading,
            onToggle = { _, _ -> },
            onCreateAndAdd = {},
            onDone = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AddToPlaylistSheetLoadedPreview() {
    SonataTheme {
        AddToPlaylistSheetContent(
            state = AddToPlaylistUiState.Loaded(
                playlists = listOf(
                    PlaylistEntity(id = 1, name = "Workout", createdAt = 0),
                    PlaylistEntity(id = 2, name = "Chill Vibes", createdAt = 0),
                    PlaylistEntity(id = 3, name = "Road Trip", createdAt = 0),
                ),
                checkedPlaylistIds = setOf(1L),
                trackCounts = mapOf(1L to 12, 2L to 1),
            ),
            onToggle = { _, _ -> },
            onCreateAndAdd = {},
            onDone = {},
        )
    }
}
