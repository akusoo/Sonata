package com.fadhli.sonata.ui.library

import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.theme.SonataTheme
import java.util.Locale

/**
 * Library screen: displays all tracks as a scrollable list. Each row is
 * clickable to trigger playback, with separate heart button for favoriting.
 * A "Favorites only" filter chip sits just below the top bar, always visible
 * — it's a filter toggle on the current list, not a navigation action, so it
 * lives here rather than as another icon in the top bar (that's reserved for
 * things that navigate elsewhere, like the existing Favorites icon).
 *
 * - [LibraryUiState.Loading]: centered progress indicator.
 * - [LibraryUiState.Loaded] with empty list: [EmptyState], branched on
 *   [LibraryUiState.Loaded.favoritesOnly] — genuinely no tracks on the
 *   device vs. the favorites-only filter matching nothing.
 * - [LibraryUiState.Loaded] with tracks: [LazyColumn] of track rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onTrackClick: (index: Int) -> Unit,
    onAddToPlaylistClick: (index: Int) -> Unit = {},
    onPlayNextClick: (index: Int) -> Unit = {},
    onToggleFavoriteClick: (index: Int) -> Unit = {},
    onFavoritesOnlyChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val favoritesOnly = (state as? LibraryUiState.Loaded)?.favoritesOnly ?: false

    Column(modifier = modifier.fillMaxSize()) {
        FilterChip(
            selected = favoritesOnly,
            onClick = { onFavoritesOnlyChange(!favoritesOnly) },
            label = { Text(stringResource(R.string.library_favorites_only_filter_label)) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        when (state) {
            is LibraryUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is LibraryUiState.Loaded -> {
                if (state.tracks.isEmpty()) {
                    if (state.favoritesOnly) {
                        EmptyState(
                            icon = Icons.Filled.FavoriteBorder,
                            title = stringResource(R.string.library_empty_favorites_title),
                            body = stringResource(R.string.library_empty_favorites_body),
                            actionLabel = stringResource(R.string.library_empty_favorites_button),
                            onAction = { onFavoritesOnlyChange(false) },
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Filled.MusicOff,
                            title = stringResource(R.string.library_empty_title),
                            body = stringResource(R.string.library_empty_body),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = state.tracks,
                            key = { _, track -> track.id },
                        ) { index, track ->
                            TrackRow(
                                track = track,
                                isFavorited = track.id in state.favoriteTrackIds,
                                onClick = { onTrackClick(index) },
                                onAddToPlaylistClick = { onAddToPlaylistClick(index) },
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
}

/**
 * A single track row, showing title, artist, duration, a heart button for
 * favoriting, and an overflow menu for actions like "Add to playlist".
 *
 * `internal`, not `private`: also used by [com.fadhli.sonata.ui.search.SearchScreen]
 * so search results render as the same row rather than a duplicate — the same
 * track shouldn't look like two different things depending on which screen
 * found it.
 */
@Composable
internal fun TrackRow(
    track: Track,
    isFavorited: Boolean,
    onClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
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
            contentDescription = null,
            modifier = Modifier
                .size(48.dp)
                .padding(end = 12.dp),
            placeholder = { RowArtworkPlaceholder() },
        )

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                imageVector = if (isFavorited) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (isFavorited) R.string.track_unfavorite_content_description
                    else R.string.track_favorite_content_description,
                ),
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
                    text = { Text(stringResource(R.string.track_overflow_add_to_playlist)) },
                    onClick = {
                        setShowMenu(false)
                        onAddToPlaylistClick()
                    },
                )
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
 * Row-scale (48dp) album art placeholder, matching
 * `QueueScreen.ArtworkPlaceholder`'s style at a bigger size. `internal`, not
 * `private`, for the same reason as [TrackRow]: also used by
 * [com.fadhli.sonata.ui.favorites.FavoritesScreen]'s row.
 */
@Composable
internal fun RowArtworkPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Formats duration in milliseconds as "m:ss" (e.g., "3:45").
 */
private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    // Locale.US explicitly — %d can render non-ASCII digit glyphs under some
    // default locales, which would visibly break an m:ss duration display.
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenLoadingPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loading,
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenEmptyPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loaded(emptyList(), emptySet()),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenEmptyFavoritesPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loaded(emptyList(), emptySet(), favoritesOnly = true),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenLoadedPreview() {
    SonataTheme {
        val fakeTracks = listOf(
            Track(
                id = 1,
                title = "Song Title One",
                artist = "Artist Name",
                artistId = 10,
                album = "Album Name",
                albumId = 100,
                durationMs = 225000, // 3:45
                trackNumber = 1,
                dateAddedSeconds = 1234567890,
                contentUri = Uri.parse("content://media/external/audio/media/1"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/100"),
            ),
            Track(
                id = 2,
                title = "Another Song",
                artist = "Different Artist",
                artistId = 11,
                album = "Different Album",
                albumId = 101,
                durationMs = 180000, // 3:00
                trackNumber = 2,
                dateAddedSeconds = 1234567900,
                contentUri = Uri.parse("content://media/external/audio/media/2"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/101"),
            ),
            Track(
                id = 3,
                title = "Yet Another Track",
                artist = "Yet Another Artist",
                artistId = 12,
                album = "Yet Another Album",
                albumId = 102,
                durationMs = 300000, // 5:00
                trackNumber = 3,
                dateAddedSeconds = 1234567910,
                contentUri = Uri.parse("content://media/external/audio/media/3"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/102"),
            ),
        )
        LibraryScreen(
            state = LibraryUiState.Loaded(fakeTracks, favoriteTrackIds = setOf(1L, 3L)),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}
