package com.fadhli.sonata.ui.favorites

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.ROW_ART_CELL
import com.fadhli.sonata.ui.theme.SonataTheme
import java.util.Locale

/**
 * Favorites screen: displays all liked tracks as a scrollable list. Each row
 * is clickable to trigger playback.
 *
 * - [FavoritesUiState.Loading]: centered progress indicator.
 * - [FavoritesUiState.Loaded] with empty list: centered empty state message.
 * - [FavoritesUiState.Loaded] with tracks: [LazyColumn] of track rows with
 *   heart icon toggles (tapping the heart removes the track from favorites).
 */
@Composable
fun FavoritesScreen(
    state: FavoritesUiState,
    onTrackClick: (index: Int) -> Unit,
    onPlayNextClick: (index: Int) -> Unit = {},
    onToggleFavoriteClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is FavoritesUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is FavoritesUiState.Loaded -> {
            if (state.tracks.isEmpty()) {
                EmptyFavoritesState(modifier = modifier)
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = state.tracks,
                        key = { _, track -> track.id },
                    ) { index, track ->
                        FavoriteTrackRow(
                            track = track,
                            onClick = { onTrackClick(index) },
                            onPlayNextClick = { onPlayNextClick(index) },
                            onToggleFavoriteClick = { onToggleFavoriteClick(index) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Empty state for the Favorites screen: shown when there are no favorited
 * tracks yet.
 */
@Composable
private fun EmptyFavoritesState(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.favorites_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Text(
                text = stringResource(R.string.favorites_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}

/**
 * A single favorited track row, showing title, artist, duration, and a
 * filled heart icon for unliking.
 */
@Composable
private fun FavoriteTrackRow(
    track: Track,
    onClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (showMenu, setShowMenu) = remember { mutableStateOf(false) }
    Row(
        modifier = modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            contentUri = track.contentUri,
            shapeKey = track.id,
            cellSize = ROW_ART_CELL,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 12.dp)
                .size(48.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp),
        )

        IconButton(
            onClick = onToggleFavoriteClick,
            modifier = Modifier.padding(start = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.favorites_unlike_content_description),
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        Box(
            modifier = Modifier.padding(start = 8.dp),
        ) {
            IconButton(
                onClick = { setShowMenu(true) },
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.track_overflow_content_description),
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { setShowMenu(false) },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.track_overflow_play_next)) },
                    onClick = {
                        setShowMenu(false)
                        onPlayNextClick()
                    },
                )
            }
        }
    }
}

/**
 * Formats duration in milliseconds as "m:ss" (e.g., "3:45").
 * Matches [LibraryScreen]'s pattern with explicit [Locale.US] to avoid
 * rendering non-ASCII digit glyphs.
 */
private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

// Previews

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenLoadingPreview() {
    SonataTheme {
        FavoritesScreen(
            state = FavoritesUiState.Loading,
            onTrackClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenEmptyPreview() {
    SonataTheme {
        FavoritesScreen(
            state = FavoritesUiState.Loaded(emptyList()),
            onTrackClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenWithTracksPreview() {
    SonataTheme {
        FavoritesScreen(
            state = FavoritesUiState.Loaded(
                listOf(
                    Track(
                        id = 1,
                        title = "Favorite Song 1",
                        artist = "Artist A",
                        artistId = 10,
                        album = "Album 1",
                        albumId = 100,
                        durationMs = 180000,
                        trackNumber = 1,
                        dateAddedSeconds = 1234567890,
                        contentUri = Uri.parse("content://media/external/audio/media/1"),
                        albumArtUri = Uri.parse("content://media/external/audio/albumart/100"),
                    ),
                    Track(
                        id = 2,
                        title = "Favorite Song 2",
                        artist = "Artist B",
                        artistId = 11,
                        album = "Album 2",
                        albumId = 101,
                        durationMs = 240000,
                        trackNumber = 2,
                        dateAddedSeconds = 1234567900,
                        contentUri = Uri.parse("content://media/external/audio/media/2"),
                        albumArtUri = Uri.parse("content://media/external/audio/albumart/101"),
                    ),
                ),
            ),
            onTrackClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}
