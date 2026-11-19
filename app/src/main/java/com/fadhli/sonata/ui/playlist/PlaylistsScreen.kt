package com.fadhli.sonata.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.sheets.PlaylistOverflowSheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.PrimaryButton
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineTextField
import com.fadhli.sonata.ui.common.truncateWithEllipsis
import com.fadhli.sonata.ui.collection.AutoCollection
import com.fadhli.sonata.ui.collection.AutoCollectionRows
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataTheme

/** Longest playlist name echoed in the delete dialog's body before it is cut with an ellipsis. */
private const val DELETE_BODY_NAME_MAX_CHARS = 32

/**
 * Playlists list screen: displays all playlists as a scrollable list.
 *
 * - [PlaylistsUiState.Loading]: centered progress indicator.
 * - [PlaylistsUiState.Loaded] with empty list: centered empty state
 *   (icon + headline + body + button to create first playlist).
 * - [PlaylistsUiState.Loaded] with playlists: [LazyColumn] of playlist rows,
 *   preceded by a "new playlist" link (when the list is not empty) and an
 *   accent rule, then a [PinnedPlaylistsSection] when anything is pinned (when
 *   not, just a 1dp spacer item holding the section's place). Each row shows
 *   the playlist name and an overflow button that opens the
 *   playlist overflow sheet (play, shuffle, rename, pin/unpin, export .m3u, delete). Tapping the row itself navigates to the playlist detail
 *   screen; pinned playlists stay in the list.
 * - The link strip above the list (i55-b) holds `+ new playlist` (only for a non-empty list) and
 *   `import .m3u` (always, so a first-time user can import too). Its dialogs come from [importDialogs].
 *
 * Dialog state (create/rename/delete) is local and ephemeral — only confirmed
 * actions call back to the ViewModel.
 */
@Composable
fun PlaylistsScreen(
    state: PlaylistsUiState,
    onPlaylistClick: (playlistId: Long) -> Unit,
    onCreateConfirm: (name: String) -> Unit,
    onRenameConfirm: (playlistId: Long, name: String) -> Unit,
    onDeleteConfirm: (playlistId: Long) -> Unit,
    onPinClick: (playlistId: Long) -> Unit,
    onUnpinClick: (playlistId: Long) -> Unit,
    onPlayClick: (playlistId: Long) -> Unit = {},
    onShuffleClick: (playlistId: Long) -> Unit = {},
    // The overflow sheet's header shows the playlist's tracks (collage, count, total time).
    playlistTracks: (playlistId: Long) -> Flow<List<Track>> = { emptyFlow() },
    // The overflow sheet's `export .m3u` row (i55-b): the caller asks the view model for the save picker.
    onExportClick: (playlistId: Long, playlistName: String) -> Unit = { _, _ -> },
    // The `import .m3u` link (i55-b): the caller opens the system open picker.
    onImportClick: () -> Unit = {},
    // The "auto" section (i53-a): the current track count of each collection (absent while it loads), and the tap
    // that opens a collection's page. Lives beside [state], not in it: the counts come from the collection view models.
    autoCounts: Map<AutoCollection, Int> = emptyMap(),
    onAutoCollectionClick: (AutoCollection) -> Unit = {},
    // The M3U import dialogs (i55-b), a stateful host the caller supplies. A slot rather than a ViewModel
    // parameter, so this screen stays stateless.
    importDialogs: @Composable () -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Which playlist's overflow sheet is open (local, ephemeral, like the dialogs below).
    var overflowTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    // Dialog state (local, ephemeral)
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    // Dialog text input state
    var createDialogName by remember { mutableStateOf("") }
    var renameDialogName by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        header()

        when (state) {
            is PlaylistsUiState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier.fillMaxSize(),
                    caption = stringResource(R.string.loading_caption),
                )
            }

            is PlaylistsUiState.Loaded -> {
                // Fixed above the scrolling list, not a list item: the pinned-section anchor
                // below has to stay item 0. The empty state keeps its own "new playlist" button,
                // so the strip there holds only the import link.
                ListsLinks(
                    showNewPlaylist = shouldShowNewPlaylistLink(state),
                    onNewPlaylistClick = { showCreateDialog = true },
                    onImportClick = onImportClick,
                )
                // Decorative accent rule (the shock accent is line/underline use only).
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(LocalSonataExtraColors.current.shock),
                )
                if (state.playlists.isEmpty()) {
                    // The auto section stays above the empty state: the collections exist without playlists.
                    Column(modifier = Modifier.fillMaxSize()) {
                        AutoCollectionRows(counts = autoCounts, onCollectionClick = onAutoCollectionClick)
                        Box(modifier = Modifier.weight(1f)) {
                            EmptyState(
                                icon = SonataIcons.Queue,
                                title = stringResource(R.string.playlist_empty_title),
                                body = stringResource(R.string.playlist_empty_body),
                                actionLabel = stringResource(R.string.playlist_empty_button),
                                onAction = { showCreateDialog = true },
                            )
                        }
                    }
                } else {
                    // Playlists list
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // Always item 0; just a 1dp spacer (no header, no semantics) while
                        // nothing is pinned. Inserting the item only when the first pin lands
                        // would let the list's key anchoring keep the old first row in place
                        // and scroll the new section off the top. It has to be 1dp, not
                        // empty: a zero-height first item is skipped when the list picks its
                        // first visible item, so the anchor would land on the row again.
                        item(key = PINNED_SECTION_KEY) {
                            if (state.pinned.isNotEmpty()) {
                                PinnedPlaylistsSection(
                                    pinned = state.pinned,
                                    onPlaylistClick = onPlaylistClick,
                                    onUnpinClick = onUnpinClick,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            } else {
                                Spacer(Modifier.height(1.dp))
                            }
                        }
                        // The auto section (i53-a) sits below the pinned section and above the playlist rows.
                        item(key = AUTO_SECTION_KEY) {
                            AutoCollectionRows(counts = autoCounts, onCollectionClick = onAutoCollectionClick)
                        }
                        items(
                            items = state.playlists,
                            key = { it.id },
                        ) { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                onRowClick = { onPlaylistClick(playlist.id) },
                                onOverflowClick = { overflowTarget = playlist },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }

        // Playlist overflow sheet. Rename and delete open the same dialogs as before; the sheet closes first.
        overflowTarget?.let { target ->
            // null until the flow has emitted, so the header shows no "0 tracks" flash.
            val tracks by remember(target.id) { playlistTracks(target.id) }
                .collectAsStateWithLifecycle(initialValue = null)
            PlaylistOverflowSheet(
                playlist = target,
                tracks = tracks,
                onPlay = { onPlayClick(target.id) },
                onShuffle = { onShuffleClick(target.id) },
                onRename = {
                    renameTarget = target
                    renameDialogName = target.name
                },
                onTogglePin = { if (target.pinnedAt != null) onUnpinClick(target.id) else onPinClick(target.id) },
                onExport = { onExportClick(target.id, target.name) },
                onDelete = { deleteTarget = target },
                onDismiss = { overflowTarget = null },
            )
        }

        // Create playlist dialog
        if (showCreateDialog) {
            ConfirmationDialog(
                title = stringResource(R.string.playlist_create_dialog_title),
                dismissLabel = stringResource(R.string.playlist_dialog_cancel),
                confirmLabel = stringResource(R.string.playlist_create_confirm),
                onDismissRequest = {
                    showCreateDialog = false
                    createDialogName = ""
                },
                onConfirm = {
                    onCreateConfirm(createDialogName)
                    showCreateDialog = false
                    createDialogName = ""
                },
                confirmEnabled = createDialogName.isNotBlank(),
            ) {
                UnderlineTextField(
                    value = createDialogName,
                    onValueChange = { createDialogName = it },
                    label = stringResource(R.string.playlist_name_label),
                    placeholder = stringResource(R.string.playlist_name_placeholder),
                )
            }
        }

        // Rename playlist dialog
        if (renameTarget != null) {
            ConfirmationDialog(
                title = stringResource(R.string.playlist_rename_dialog_title),
                dismissLabel = stringResource(R.string.playlist_dialog_cancel),
                confirmLabel = stringResource(R.string.playlist_rename_confirm),
                onDismissRequest = {
                    renameTarget = null
                    renameDialogName = ""
                },
                onConfirm = {
                    if (renameTarget != null) {
                        onRenameConfirm(renameTarget!!.id, renameDialogName)
                        renameTarget = null
                        renameDialogName = ""
                    }
                },
                confirmEnabled = renameDialogName.isNotBlank(),
            ) {
                UnderlineTextField(
                    value = renameDialogName,
                    onValueChange = { renameDialogName = it },
                    label = stringResource(R.string.playlist_name_label),
                    placeholder = stringResource(R.string.playlist_name_placeholder),
                )
            }
        }

        // Delete playlist dialog
        if (deleteTarget != null) {
            val deleteName = truncateWithEllipsis(deleteTarget!!.name, DELETE_BODY_NAME_MAX_CHARS)
            // null until the flow has emitted, so the body never flashes "0 songs".
            val deleteCount by remember(deleteTarget!!.id) { playlistTracks(deleteTarget!!.id) }
                .collectAsStateWithLifecycle(initialValue = null)
            val count = deleteCount?.size
            ConfirmationDialog(
                title = stringResource(R.string.playlist_delete_title),
                // A long name is cut so it cannot push the actions off a short dialog.
                body = if (count == null) {
                    stringResource(R.string.playlist_delete_body, deleteName)
                } else {
                    pluralStringResource(R.plurals.playlist_delete_body_count, count, deleteName, count)
                },
                dismissLabel = stringResource(R.string.playlist_dialog_cancel),
                confirmLabel = stringResource(R.string.playlist_delete_confirm),
                onDismissRequest = {
                    deleteTarget = null
                },
                onConfirm = {
                    if (deleteTarget != null) {
                        onDeleteConfirm(deleteTarget!!.id)
                        deleteTarget = null
                    }
                },
                destructive = true,
            )
        }

        importDialogs()
    }
}

/**
 * The link strip fixed under the nav rule: `+ NEW PLAYLIST` (only when [showNewPlaylist], see
 * [shouldShowNewPlaylistLink]) and `IMPORT .M3U` (i55-b), side by side from the 22dp margin. Each link is a
 * 48dp-tall target; the visible text is uppercase, TalkBack reads the natural-case description.
 */
@Composable
private fun ListsLinks(
    showNewPlaylist: Boolean,
    onNewPlaylistClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showNewPlaylist) {
            PrimaryButton(
                text = stringResource(R.string.playlist_new_link),
                onClick = onNewPlaylistClick,
                leadingIcon = SonataIcons.Plus,
                contentDescription = stringResource(R.string.playlist_new_link_content_description),
            )
        }
        ListsLink(
            text = stringResource(R.string.playlist_import_link),
            description = stringResource(R.string.playlist_import_link_content_description),
            onClick = onImportClick,
        )
    }
}

/** One secondary text link of the [ListsLinks] strip: Archivo Bold 15 in ink with a dashed underline. */
@Composable
private fun ListsLink(text: String, description: String, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            modifier = Modifier
                .clearAndSetSemantics {}
                .drawBehind {
                    val stroke = 2.dp.toPx()
                    val y = size.height - stroke / 2
                    drawLine(
                        color = ink,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    )
                }
                .padding(bottom = 6.dp),
        )
    }
}

/**
 * A single playlist row: the name (two lines, ellipsized) and an overflow button that opens the playlist
 * overflow sheet (play, shuffle, rename, pin/unpin, delete). The row itself (when clicked) navigates to the
 * playlist detail screen; the overflow button is its own action, not part of that click.
 */
@Composable
private fun PlaylistRow(
    playlist: PlaylistEntity,
    onRowClick: () -> Unit,
    onOverflowClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clickable(onClick = onRowClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = onOverflowClick) {
            Icon(
                imageVector = SonataIcons.Kebab,
                contentDescription = stringResource(R.string.playlist_overflow_named_content_description, playlist.name),
            )
        }
    }
}

/** Key of the pinned section's item; a `String` so it can never collide with a playlist's `Long` id. */
private const val PINNED_SECTION_KEY = "pinned-section"

/** Key of the auto collections section's item (i53-a); a `String`, like [PINNED_SECTION_KEY]. */
private const val AUTO_SECTION_KEY = "auto-section"

// --- Previews ---

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistsScreenLoadingPreview() {
    SonataTheme {
        PlaylistsScreen(
            state = PlaylistsUiState.Loading,
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
            onPinClick = {},
            onUnpinClick = {},
            header = { Text("Playlists") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistsScreenEmptyPreview() {
    SonataTheme {
        PlaylistsScreen(
            state = PlaylistsUiState.Loaded(emptyList()),
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
            onPinClick = {},
            onUnpinClick = {},
            header = { Text("Playlists") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistsScreenLoadedPreview() {
    SonataTheme {
        val fakePlaylists = listOf(
            PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 1234567890L),
            PlaylistEntity(id = 2L, name = "Sunday Reset", createdAt = 1234567900L),
            PlaylistEntity(id = 3L, name = "Focus Sessions", createdAt = 1234567910L, pinnedAt = 1234568000L),
        )
        PlaylistsScreen(
            state = PlaylistsUiState.Loaded(fakePlaylists),
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
            onPinClick = {},
            onUnpinClick = {},
            header = { Text("Playlists") },
        )
    }
}
