package com.fadhli.sonata.ui.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Playlists list screen: displays all playlists as a scrollable list.
 *
 * - [PlaylistsUiState.Loading]: centered progress indicator.
 * - [PlaylistsUiState.Loaded] with empty list: centered empty state
 *   (icon + headline + body + button to create first playlist).
 * - [PlaylistsUiState.Loaded] with playlists: [LazyColumn] of playlist rows.
 *   Each row shows the playlist name and has an overflow menu (Rename/Delete).
 *   Tapping the row itself navigates to the playlist detail screen.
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
    modifier: Modifier = Modifier,
) {
    // Dialog state (local, ephemeral)
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    // Dialog text input state
    var createDialogName by remember { mutableStateOf("") }
    var renameDialogName by remember { mutableStateOf("") }

    when (state) {
        is PlaylistsUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is PlaylistsUiState.Loaded -> {
            if (state.playlists.isEmpty()) {
                // Empty state: icon + headline + body + button
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )

                    Text(
                        text = stringResource(R.string.playlist_empty_title),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    Text(
                        text = stringResource(R.string.playlist_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background,
                        ),
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        Text(stringResource(R.string.playlist_empty_button))
                    }
                }
            } else {
                // Playlists list
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                ) {
                    items(
                        items = state.playlists,
                        key = { it.id },
                    ) { playlist ->
                        PlaylistRow(
                            playlist = playlist,
                            onRowClick = { onPlaylistClick(playlist.id) },
                            onRenameClick = {
                                renameTarget = playlist
                                renameDialogName = playlist.name
                            },
                            onDeleteClick = {
                                deleteTarget = playlist
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            // Create playlist dialog
            if (showCreateDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showCreateDialog = false
                        createDialogName = ""
                    },
                    title = {
                        Text(stringResource(R.string.playlist_create_dialog_title))
                    },
                    text = {
                        OutlinedTextField(
                            value = createDialogName,
                            onValueChange = { createDialogName = it },
                            label = { Text(stringResource(R.string.playlist_name_label)) },
                            placeholder = { Text(stringResource(R.string.playlist_name_placeholder)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (createDialogName.isNotBlank()) {
                                    onCreateConfirm(createDialogName)
                                    showCreateDialog = false
                                    createDialogName = ""
                                }
                            },
                        ) {
                            Text(stringResource(R.string.playlist_create_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showCreateDialog = false
                                createDialogName = ""
                            },
                        ) {
                            Text(stringResource(R.string.playlist_dialog_cancel))
                        }
                    },
                )
            }

            // Rename playlist dialog
            if (renameTarget != null) {
                AlertDialog(
                    onDismissRequest = {
                        renameTarget = null
                        renameDialogName = ""
                    },
                    title = {
                        Text(stringResource(R.string.playlist_rename_dialog_title))
                    },
                    text = {
                        OutlinedTextField(
                            value = renameDialogName,
                            onValueChange = { renameDialogName = it },
                            label = { Text(stringResource(R.string.playlist_name_label)) },
                            placeholder = { Text(stringResource(R.string.playlist_name_placeholder)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (renameDialogName.isNotBlank() && renameTarget != null) {
                                    onRenameConfirm(renameTarget!!.id, renameDialogName)
                                    renameTarget = null
                                    renameDialogName = ""
                                }
                            },
                        ) {
                            Text(stringResource(R.string.playlist_rename_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                renameTarget = null
                                renameDialogName = ""
                            },
                        ) {
                            Text(stringResource(R.string.playlist_dialog_cancel))
                        }
                    },
                )
            }

            // Delete playlist dialog
            if (deleteTarget != null) {
                AlertDialog(
                    onDismissRequest = {
                        deleteTarget = null
                    },
                    title = {
                        Text(
                            stringResource(
                                R.string.playlist_delete_title,
                                deleteTarget!!.name,
                            )
                        )
                    },
                    text = {
                        Text(stringResource(R.string.playlist_delete_body))
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (deleteTarget != null) {
                                    onDeleteConfirm(deleteTarget!!.id)
                                    deleteTarget = null
                                }
                            },
                        ) {
                            Text(stringResource(R.string.playlist_delete_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                deleteTarget = null
                            },
                        ) {
                            Text(stringResource(R.string.playlist_delete_cancel))
                        }
                    },
                )
            }
        }
    }
}

/**
 * A single playlist row, showing the playlist name and an overflow menu.
 * The row itself (when clicked) navigates to the playlist detail screen.
 * The overflow menu provides Rename and Delete actions.
 */
@Composable
private fun PlaylistRow(
    playlist: PlaylistEntity,
    onRowClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clickable(onClick = onRowClick)
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = null,
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_overflow_rename)) },
                onClick = {
                    menuExpanded = false
                    onRenameClick()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_overflow_delete)) },
                onClick = {
                    menuExpanded = false
                    onDeleteClick()
                },
            )
        }
    }
}

// --- Previews ---

@Preview(showBackground = true)
@Composable
private fun PlaylistsScreenLoadingPreview() {
    SonataTheme {
        PlaylistsScreen(
            state = PlaylistsUiState.Loading,
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaylistsScreenEmptyPreview() {
    SonataTheme {
        PlaylistsScreen(
            state = PlaylistsUiState.Loaded(emptyList()),
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaylistsScreenLoadedPreview() {
    SonataTheme {
        val fakePlaylists = listOf(
            PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 1234567890L),
            PlaylistEntity(id = 2L, name = "Sunday Reset", createdAt = 1234567900L),
            PlaylistEntity(id = 3L, name = "Focus Sessions", createdAt = 1234567910L),
        )
        PlaylistsScreen(
            state = PlaylistsUiState.Loaded(fakePlaylists),
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
        )
    }
}
