package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.LedgerTrackRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.SonataTheme

/** The genre's square art in the header: torn like every other art tile, not clipped (only circles are). */
private val GENRE_ART_SIZE = 120.dp

/**
 * Genre detail (i54-a): a square 120dp art from the genre's representative track, the name (the "No genre"
 * entry gets the localized label) and `N tracks · Hh Mm`, `play all` / `shuffle`, then a TRACKS section of
 * [LedgerTrackRow]s: a tap plays the genre from that row, the `⋯` opens the track overflow sheet (hosted by
 * MainActivity, like the Library rows). [onNotFound] is called once if the genre is gone so the caller can
 * navigate back.
 */
@Composable
fun GenreDetailScreen(
    state: GenreDetailUiState,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onTrackOverflowClick: (index: Int) -> Unit,
    onNotFound: () -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            is GenreDetailUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                caption = stringResource(R.string.loading_caption),
            )

            is GenreDetailUiState.NotFound -> {
                val currentOnNotFound by rememberUpdatedState(onNotFound)
                LaunchedEffect(Unit) { currentOnNotFound() }
                Box(modifier = Modifier.fillMaxSize())
            }

            is GenreDetailUiState.Loaded -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "header") { GenreHeader(state.genre) }
                item(key = "actions") {
                    DetailActions(
                        onPlayAll = onPlayAll,
                        onShuffle = onShuffle,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                item(key = "tracksHeader") { SectionHeader(stringResource(R.string.detail_section_tracks)) }
                itemsIndexed(items = state.tracks, key = { _, track -> track.id }) { index, track ->
                    LedgerTrackRow(
                        track = track,
                        showDivider = showsDividerAfter(index, state.tracks.size),
                        onClick = { onTrackClick(index) },
                        onOverflowClick = { onTrackOverflowClick(index) },
                        isFavorite = track.id in state.favoriteTrackIds,
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreHeader(genre: Genre) {
    val colors = MaterialTheme.colorScheme
    val name = genre.name ?: stringResource(R.string.library_genre_no_genre)
    val meta = stringResource(
        R.string.detail_genre_meta,
        pluralStringResource(R.plurals.detail_track_count, genre.trackCount, genre.trackCount),
        formatHoursMinutes(genre.durationMs),
    )
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            contentUri = genre.representativeTrackUri,
            shapeKey = genre.id,
            cellSize = cellSizeForTile(GENRE_ART_SIZE),
            contentDescription = null,
            modifier = Modifier.size(GENRE_ART_SIZE),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name.uppercase(),
                style = DetailTitleStyle,
                color = colors.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(text = meta, style = DetailMetaStyle, color = colors.onSurfaceVariant)
        }
    }
}

// Previews

private fun previewTrack(id: Long, title: String) = Track(
    id = id,
    title = title,
    artist = "Artist Name",
    artistId = 1,
    album = "Album $id",
    albumId = id,
    durationMs = 200_000L + id * 7_000,
    trackNumber = id.toInt(),
    dateAddedSeconds = 0,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/$id"),
    genre = "Rock",
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun GenreDetailLoadedPreview() {
    SonataTheme {
        GenreDetailScreen(
            state = GenreDetailUiState.Loaded(
                genre = Genre(
                    id = 2L, name = "Rock", trackCount = 3,
                    representativeTrackId = 1L,
                    representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
                    durationMs = 1_200_000,
                ),
                tracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song"), previewTrack(3, "Third Song")),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onTrackOverflowClick = {}, onNotFound = {},
            header = { Text("Back header") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun GenreDetailNoGenrePreview() {
    SonataTheme {
        GenreDetailScreen(
            state = GenreDetailUiState.Loaded(
                genre = Genre(
                    id = NO_GENRE_ID, name = null, trackCount = 1,
                    representativeTrackId = 4L,
                    representativeTrackUri = Uri.parse("content://media/external/audio/media/4"),
                ),
                tracks = listOf(previewTrack(4, "Untagged Song")),
                favoriteTrackIds = emptySet(),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onTrackOverflowClick = {}, onNotFound = {},
            header = { Text("Back header") },
        )
    }
}
