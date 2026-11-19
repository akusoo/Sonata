package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.FavoriteMark
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.nowplaying.formatDuration
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val AVATAR_SIZE = 120.dp
private val STRIP_TILE_SIZE = 110.dp
private val TRACK_ART_SIZE = 40.dp

private val StripTitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
)

private val StripYearStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.sp,
)

/**
 * Artist detail: a circular 120dp avatar with the name and
 * `N albums · M tracks · Hh Mm`, `play all` / `shuffle`, an ALBUMS strip
 * (horizontal scroll; a tile opens that album's detail via [onAlbumClick], a
 * nested push), and a TRACKS section of ledger rows WITH per-row art (unlike
 * album detail, where the art is the header). [onNotFound] is called once if
 * the artist is gone so the caller can navigate back.
 */
@Composable
fun ArtistDetailScreen(
    state: ArtistDetailUiState,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onNotFound: () -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            is ArtistDetailUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                caption = stringResource(R.string.loading_caption),
            )

            is ArtistDetailUiState.NotFound -> {
                val currentOnNotFound by rememberUpdatedState(onNotFound)
                LaunchedEffect(Unit) { currentOnNotFound() }
                Box(modifier = Modifier.fillMaxSize())
            }

            is ArtistDetailUiState.Loaded -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "header") { ArtistHeader(state.artist) }
                item(key = "actions") {
                    DetailActions(
                        onPlayAll = onPlayAll,
                        onShuffle = onShuffle,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (state.albums.isNotEmpty()) {
                    item(key = "albumsHeader") { SectionHeader(stringResource(R.string.detail_section_albums)) }
                    item(key = "albumsStrip") { AlbumStrip(state.albums, onAlbumClick) }
                }
                item(key = "tracksHeader") { SectionHeader(stringResource(R.string.detail_section_tracks)) }
                itemsIndexed(items = state.tracks, key = { _, track -> track.id }) { index, track ->
                    LedgerRow(
                        title = track.title,
                        secondary = track.album,
                        onClick = { onTrackClick(index) },
                        showDivider = showsDividerAfter(index, state.tracks.size),
                        leading = {
                            AlbumArt(
                                contentUri = track.contentUri,
                                shapeKey = track.id,
                                cellSize = cellSizeForTile(TRACK_ART_SIZE),
                                contentDescription = null,
                                modifier = Modifier.size(TRACK_ART_SIZE),
                            )
                        },
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (track.id in state.favoriteTrackIds) FavoriteMark()
                                Text(
                                    text = formatDuration(track.durationMs),
                                    style = SonataData,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistHeader(artist: Artist) {
    val colors = MaterialTheme.colorScheme
    val meta = stringResource(
        R.string.detail_artist_meta,
        pluralStringResource(R.plurals.library_artist_album_count, artist.albumCount, artist.albumCount),
        pluralStringResource(R.plurals.library_artist_track_count, artist.trackCount, artist.trackCount),
        formatHoursMinutes(artist.durationMs),
    )
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A circular clip on a circular element (the documented exception to "never clip"): the
        // torn corners baked into the bitmap are simply cropped away.
        AlbumArt(
            contentUri = artist.representativeTrackUri,
            shapeKey = artist.id,
            cellSize = cellSizeForTile(AVATAR_SIZE),
            contentDescription = null,
            modifier = Modifier
                .size(AVATAR_SIZE)
                .clip(CircleShape),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name.uppercase(),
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

@Composable
private fun AlbumStrip(albums: List<Album>, onAlbumClick: (Album) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items = albums, key = { it.id }) { album ->
            Column(
                modifier = Modifier
                    .width(STRIP_TILE_SIZE)
                    // The press stamp (M-09), not a ripple, as on the Albums grid tiles.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = rememberPressStamp(),
                        role = Role.Button,
                    ) { onAlbumClick(album) },
            ) {
                AlbumArt(
                    contentUri = album.representativeTrackUri,
                    shapeKey = album.id,
                    cellSize = cellSizeForTile(STRIP_TILE_SIZE),
                    contentDescription = null,
                    modifier = Modifier.size(STRIP_TILE_SIZE),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = album.title,
                    style = StripTitleStyle,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                album.year?.let { year ->
                    Text(text = year.toString(), style = StripYearStyle, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

// Previews

private fun previewTrack(id: Long, title: String) = Track(
    id = id,
    title = title,
    artist = "Artist Name",
    artistId = 1,
    album = if (id % 2 == 0L) "Second Album" else "First Album",
    albumId = 1,
    durationMs = 200_000L + id * 7_000,
    trackNumber = id.toInt(),
    dateAddedSeconds = 0,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/1"),
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun ArtistDetailLoadedPreview() {
    SonataTheme {
        val albums = (1L..4L).map {
            Album(
                id = it, title = "Album Number $it", artist = "Artist Name", artistId = 1, trackCount = 10,
                albumArtUri = Uri.parse("content://media/external/audio/albumart/$it"),
                representativeTrackUri = Uri.parse("content://media/external/audio/media/$it"),
                year = 2000 + it.toInt(),
            )
        }
        ArtistDetailScreen(
            state = ArtistDetailUiState.Loaded(
                artist = Artist(
                    id = 1, name = "Artist Name", trackCount = 24, albumCount = 4,
                    representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
                    durationMs = 6_000_000,
                ),
                albums = albums,
                tracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song"), previewTrack(3, "Third Song")),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onAlbumClick = {}, onNotFound = {},
            header = { Text("Back header") },
        )
    }
}
