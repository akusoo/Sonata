package com.fadhli.sonata.ui.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Content composable for the "add to playlist" bottom sheet. Stateless —
 * takes state and intent callbacks from the ViewModel.
 *
 * Layout:
 * - Title: "Add to playlist"
 * - Action row: "New playlist" button
 * - Scrollable list of playlists with checkmarks (checked if in [state.checkedPlaylistIds])
 * - Tapping a playlist row calls [onToggle]
 * - Tapping "New playlist" opens an inline dialog for name input
 */
@Composable
fun AddToPlaylistSheetContent(
    state: AddToPlaylistUiState,
    onToggle: (playlistId: Long, playlistName: String) -> Unit,
    onCreateAndAdd: (name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        // Title
        Text(
            text = stringResource(R.string.add_to_playlist_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        )

        when (state) {
            is AddToPlaylistUiState.Loading -> {
                // Loading indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is AddToPlaylistUiState.Loaded -> {
                // New playlist action button
                NewPlaylistButton(
                    onCreateAndAdd = onCreateAndAdd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )

                // Playlist list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    items(
                        items = state.playlists,
                        key = { it.id },
                    ) { playlist ->
                        PlaylistCheckableRow(
                            playlist = playlist,
                            isChecked = playlist.id in state.checkedPlaylistIds,
                            onToggle = { onToggle(playlist.id, playlist.name) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Button/row for creating a new playlist. Tapping opens an inline dialog
 * for name input.
 */
@Composable
private fun NewPlaylistButton(
    onCreateAndAdd: (name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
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

    Row(
        modifier = modifier
            .clickable { setShowDialog(true) }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = stringResource(R.string.add_to_playlist_new),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * A single playlist row with a checkmark indicating whether the track is in
 * this playlist. Tapping calls [onToggle].
 */
@Composable
private fun PlaylistCheckableRow(
    playlist: PlaylistEntity,
    isChecked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clickable(onClick = onToggle)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (isChecked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.playlist_create_dialog_title))
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = setName,
                label = { Text(stringResource(R.string.playlist_name_label)) },
                placeholder = { Text(stringResource(R.string.playlist_name_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.playlist_dialog_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(name)
                },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.playlist_create_confirm))
            }
        },
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun AddToPlaylistSheetLoadingPreview() {
    SonataTheme {
        AddToPlaylistSheetContent(
            state = AddToPlaylistUiState.Loading,
            onToggle = { _, _ -> },
            onCreateAndAdd = {},
        )
    }
}

@Preview(showBackground = true)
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
            ),
            onToggle = { _, _ -> },
            onCreateAndAdd = {},
        )
    }
}
