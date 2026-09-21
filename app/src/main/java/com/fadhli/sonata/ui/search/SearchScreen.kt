package com.fadhli.sonata.ui.search

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.library.TrackRow
import com.fadhli.sonata.ui.common.truncateWithEllipsis
import com.fadhli.sonata.ui.theme.SonataTheme

/** Longest query echoed in the "no results" copy before it is cut with an ellipsis. */
private const val NO_RESULTS_QUERY_MAX_CHARS = 24

/**
 * Search screen: displays filtered search results as a scrollable list.
 * Users can type in the search field (rendered via the header slot) to filter
 * the library by song title, artist, or album, with results updating live
 * as they type.
 *
 * - [SearchUiState.Loading]: centered progress indicator.
 * - [SearchUiState.Loaded] with blank query: centered resting-hint text.
 * - [SearchUiState.Loaded] with query but zero results: centered no-results message.
 * - [SearchUiState.Loaded] with results: [LazyColumn] of track rows.
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    onTrackClick: (index: Int) -> Unit,
    onAddToPlaylistClick: (index: Int) -> Unit,
    onPlayNextClick: (index: Int) -> Unit,
    onToggleFavoriteClick: (index: Int) -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()

        when (state) {
            is SearchUiState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier.fillMaxSize(),
                    caption = stringResource(R.string.loading_caption),
                )
            }

            is SearchUiState.Loaded -> when {
                state.query.isBlank() -> EmptyState(
                    icon = Icons.Filled.Search,
                    title = stringResource(R.string.search_idle_title),
                    body = stringResource(R.string.search_idle_body),
                )

                state.results.isEmpty() -> EmptyState(
                    icon = Icons.Filled.SearchOff,
                    title = stringResource(R.string.search_no_results_title),
                    // A long query is cut so it cannot blow up the block.
                    body = stringResource(
                        R.string.search_no_results_body,
                        truncateWithEllipsis(state.query, NO_RESULTS_QUERY_MAX_CHARS),
                    ),
                )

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
                                .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

// Previews

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchScreenLoadingPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loading,
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Search") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchScreenRestingPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loaded(
                query = "",
                results = emptyList(),
                favoriteTrackIds = emptySet(),
            ),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Search") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchScreenNoResultsPreview() {
    SonataTheme {
        SearchScreen(
            state = SearchUiState.Loaded(
                query = "a query that is much too long to echo back in full",
                results = emptyList(),
                favoriteTrackIds = emptySet(),
            ),
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Search") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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
            onTrackClick = {},
            onAddToPlaylistClick = {},
            onPlayNextClick = {},
            onToggleFavoriteClick = {},
            header = { Text("Search") },
        )
    }
}
