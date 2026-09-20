package com.fadhli.sonata.ui.search

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.library.TrackRow
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Search screen: displays filtered search results as a scrollable list.
 * Users can type to filter the library by song title, artist, or album,
 * with results updating live as they type.
 *
 * - [SearchUiState.Loading]: centered progress indicator.
 * - [SearchUiState.Loaded] with blank query: centered resting-hint text.
 * - [SearchUiState.Loaded] with query but zero results: centered no-results message.
 * - [SearchUiState.Loaded] with results: search field at top followed by
 *   [LazyColumn] of track rows.
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onAddToPlaylistClick: (index: Int) -> Unit,
    onPlayNextClick: (index: Int) -> Unit,
    onToggleFavoriteClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            // Not state.query: that round-trips through the async filter
            // pipeline, and a value that lags the keystroke scrambles typing.
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_field_placeholder)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )

        when (state) {
            is SearchUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is SearchUiState.Loaded -> when {
                state.query.isBlank() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.search_resting_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.results.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.search_no_results, state.query),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(state.results, key = { _, track -> track.id }) { index, track ->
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

// Previews

@Preview(showBackground = true)
@Composable
private fun SearchScreenLoadingPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loading,
            query = "",
            onQueryChange = {},
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchScreenRestingPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loaded(
                query = "",
                results = emptyList(),
                favoriteTrackIds = emptySet(),
            ),
            query = "",
            onQueryChange = {},
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchScreenWithResultsPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loaded(
                query = "drive",
                results = listOf(
                    Track(
                        id = 1,
                        title = "Evening Drive",
                        artist = "Artist A",
                        artistId = 10,
                        album = "Album 1",
                        albumId = 100,
                        durationMs = 225000,
                        trackNumber = 1,
                        dateAddedSeconds = 1234567890,
                        contentUri = Uri.parse("content://media/external/audio/media/1"),
                        albumArtUri = Uri.parse("content://media/external/audio/albumart/100"),
                    ),
                    Track(
                        id = 2,
                        title = "Night Drive Home",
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
                favoriteTrackIds = setOf(1L),
            ),
            query = "drive",
            onQueryChange = {},
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
        )
    }
}
