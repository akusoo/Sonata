package com.fadhli.sonata.ui.library

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.ROW_ART_CELL
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.theme.SonataTheme
import java.util.Locale

/**
 * Library screen: displays all tracks as a scrollable list. Each row is
 * clickable to trigger playback, with separate heart button for favoriting.
 * A sort dropdown and "Favorites only" filter chip sit directly under the header,
 * always visible — they're filter toggles on the current list, not navigation
 * actions, so they live here rather than in the top bar.
 *
 * - [LibraryUiState.Loading]: centered [LoadingIndicator] with the "scanning your library…" caption.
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
    sortOrder: SortOrder? = null,
    onSortOrderChange: (SortOrder) -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val favoritesOnly = (state as? LibraryUiState.Loaded)?.favoritesOnly ?: false

    Column(modifier = modifier.fillMaxSize()) {
        header()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = favoritesOnly,
                onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                label = { Text(stringResource(R.string.library_favorites_only_filter_label)) },
            )

            var showSortMenu by remember { mutableStateOf(false) }
            // The IconButton is a 48dp target with a 24dp icon centred in it; nudge it into the
            // row's end padding so the icon's right edge lines up with the 22dp margin.
            Box(modifier = Modifier.offset(x = 12.dp)) {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.library_sort_content_description),
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                ) {
                    val sortOptions = listOf(
                        SortOrder.TITLE to R.string.library_sort_title,
                        SortOrder.ARTIST to R.string.library_sort_artist,
                        SortOrder.ALBUM to R.string.library_sort_album,
                        SortOrder.DATE_ADDED to R.string.library_sort_date_added,
                        SortOrder.DURATION to R.string.library_sort_duration,
                    )
                    sortOptions.forEach { (order, labelRes) ->
                        val isSelected = order == sortOrder
                        DropdownMenuItem(
                            text = { Text(stringResource(labelRes)) },
                            onClick = {
                                showSortMenu = false
                                onSortOrderChange(order)
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.semantics { selected = isSelected },
                        )
                    }
                }
            }
        }

        when (state) {
            is LibraryUiState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier.fillMaxSize(),
                    caption = stringResource(R.string.library_loading_caption),
                )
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
                                    .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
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
            shapeKey = track.id,
            cellSize = ROW_ART_CELL,
            contentDescription = null,
            // padding before size: the 12dp gap sits outside the 48dp tile, so
            // the tile is a true square (size-then-padding shrank it to 36x48).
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenLoadingPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loading,
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Library") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenEmptyPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loaded(emptyList(), emptySet()),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Library") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenEmptyFavoritesPreview() {
    SonataTheme {
        LibraryScreen(
            state = LibraryUiState.Loaded(emptyList(), emptySet(), favoritesOnly = true),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Library") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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
            header = { Text("Library") },
        )
    }
}
