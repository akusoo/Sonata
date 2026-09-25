package com.fadhli.sonata.ui.library

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.ROW_ART_CELL
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Library screen with three sub-tabs under the header: Tracks, Albums, Artists
 * (see [LibrarySubTabRow]). The selected tab is plain saveable state that
 * starts on Tracks on every fresh entry; it is not persisted anywhere.
 *
 * - Tracks: the sort / filter entry point (the sort icon on the sub-tab row, or [LibraryFilterLine] under it once something is active) and a ledger of
 *   track rows (dashed dividers, press stamp). Each row is clickable to play,
 *   with a heart to favorite and an overflow menu.
 *   - [LibraryUiState.Loading]: centered [LoadingIndicator] with the "scanning your library…" caption.
 *   - [LibraryUiState.Loaded] with an empty list: [EmptyState], branched on
 *     [LibraryUiState.Loaded.favoritesOnly] (no tracks on the device vs. the
 *     favorites filter matching nothing).
 * - Albums: [AlbumsGrid]; Artists: [ArtistsList]. Each collects its own flow only
 *   while its tab is showing, so a tab that is not open costs nothing.
 *   [onAlbumClick] and [onArtistClick] are no-ops until 3c-5a's detail screens.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    albumsState: StateFlow<CollectionUiState<Album>>,
    artistsState: StateFlow<CollectionUiState<Artist>>,
    onTrackClick: (index: Int) -> Unit,
    onAddToPlaylistClick: (index: Int) -> Unit = {},
    onPlayNextClick: (index: Int) -> Unit = {},
    onToggleFavoriteClick: (index: Int) -> Unit = {},
    onFavoritesOnlyChange: (Boolean) -> Unit = {},
    onSortOrderChange: (SortOrder) -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    initialTab: LibraryTab = LibraryTab.TRACKS,
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    // Hoisted above the tab switch: each tab's list leaves composition when another tab is
    // selected, and its own state would be lost with it (back on Tracks you would be at the top).
    val tracksListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()

    Column(modifier = modifier.fillMaxSize()) {
        header()

        val loaded = state as? LibraryUiState.Loaded
        val sortIconInTabRow = selectedTab == LibraryTab.TRACKS && loaded != null &&
            !showEntryLine(loaded.favoritesOnly, loaded.sortOrder, loaded.sortDirection)
        LibrarySubTabRow(
            selected = selectedTab,
            onSelect = { selectedTab = it },
            trailing = if (sortIconInTabRow && loaded != null) {
                {
                    SortIconButton(
                        sortOrder = loaded.sortOrder,
                        favoritesOnly = loaded.favoritesOnly,
                        onSortOrderChange = onSortOrderChange,
                        onFavoritesOnlyChange = onFavoritesOnlyChange,
                    )
                }
            } else {
                null
            },
        )

        when (selectedTab) {
            LibraryTab.TRACKS -> TracksTab(
                state = state,
                onTrackClick = onTrackClick,
                onAddToPlaylistClick = onAddToPlaylistClick,
                onPlayNextClick = onPlayNextClick,
                onToggleFavoriteClick = onToggleFavoriteClick,
                onFavoritesOnlyChange = onFavoritesOnlyChange,
                onSortOrderChange = onSortOrderChange,
                listState = tracksListState,
            )
            LibraryTab.ALBUMS -> {
                val albums by albumsState.collectAsStateWithLifecycle()
                when (val current = albums) {
                    is CollectionUiState.Loading -> LibraryLoading()
                    is CollectionUiState.Loaded -> if (current.items.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.MusicOff,
                            title = stringResource(R.string.library_albums_empty_title),
                            body = stringResource(R.string.library_albums_empty_body),
                        )
                    } else {
                        AlbumsGrid(albums = current.items, onAlbumClick = onAlbumClick, gridState = albumsGridState)
                    }
                }
            }
            LibraryTab.ARTISTS -> {
                val artists by artistsState.collectAsStateWithLifecycle()
                when (val current = artists) {
                    is CollectionUiState.Loading -> LibraryLoading()
                    is CollectionUiState.Loaded -> if (current.items.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.MusicOff,
                            title = stringResource(R.string.library_artists_empty_title),
                            body = stringResource(R.string.library_artists_empty_body),
                        )
                    } else {
                        ArtistsList(artists = current.items, onArtistClick = onArtistClick, listState = artistsListState)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryLoading() {
    LoadingIndicator(
        modifier = Modifier.fillMaxSize(),
        caption = stringResource(R.string.library_loading_caption),
    )
}

@Composable
private fun TracksTab(
    state: LibraryUiState,
    onTrackClick: (index: Int) -> Unit,
    onAddToPlaylistClick: (index: Int) -> Unit,
    onPlayNextClick: (index: Int) -> Unit,
    onToggleFavoriteClick: (index: Int) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    listState: LazyListState,
) {
    when (state) {
        is LibraryUiState.Loading -> LibraryLoading()

        is LibraryUiState.Loaded -> {
            // Nothing active: the sort icon is in the sub-tab row above, so no row here at all.
            if (showEntryLine(state.favoritesOnly, state.sortOrder, state.sortDirection)) {
                LibraryFilterLine(
                    sortOrder = state.sortOrder,
                    sortDirection = state.sortDirection,
                    favoritesOnly = state.favoritesOnly,
                    onSortOrderChange = onSortOrderChange,
                    onFavoritesOnlyChange = onFavoritesOnlyChange,
                )
            }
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
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = state.tracks,
                        key = { _, track -> track.id },
                    ) { index, track ->
                        LedgerTrackRow(
                            track = track,
                            isFavorited = track.id in state.favoriteTrackIds,
                            showDivider = showsDividerAfter(index, state.tracks.size),
                            onClick = { onTrackClick(index) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(index) },
                            onPlayNextClick = { onPlayNextClick(index) },
                            onToggleFavoriteClick = { onToggleFavoriteClick(index) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * A Tracks-tab row: a [LedgerRow] with the art, title, artist and duration,
 * then the heart and overflow menu (kept from the old row: taking them away
 * would be a regression, not a restyle).
 */
@Composable
private fun LedgerTrackRow(
    track: Track,
    isFavorited: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
) {
    LedgerRow(
        title = track.title,
        secondary = track.artist,
        onClick = onClick,
        showDivider = showDivider,
        leading = {
            AlbumArt(
                contentUri = track.contentUri,
                shapeKey = track.id,
                cellSize = ROW_ART_CELL,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        trailing = {
            // Nudged 12dp right, the same as the sort icon in the sub-tab row (SortIconButton): a 48dp
            // IconButton centres its 24dp glyph, so the glyph's right edge sits ~12dp inside the
            // target. The nudge puts the glyphs (not just the touch targets) on the 22dp margin, in
            // line with the sort icon above. The whole cluster moves together; the targets stay 48dp.
            Row(
                modifier = Modifier.offset(x = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TrackFavoriteButton(isFavorited = isFavorited, onClick = onToggleFavoriteClick)
                TrackOverflowMenu(
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onPlayNextClick = onPlayNextClick,
                )
            }
        },
    )
}

/**
 * A single track row, showing title, artist, duration, a heart button for
 * favoriting, and an overflow menu for actions like "Add to playlist".
 *
 * `internal`, not `private`: also used by [com.fadhli.sonata.ui.search.SearchScreen]
 * so search results render as the same row rather than a duplicate. (The
 * Library's Tracks tab has moved to [LedgerRow]; Search keeps this row until
 * its own restyle.)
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

        TrackFavoriteButton(
            isFavorited = isFavorited,
            onClick = onToggleFavoriteClick,
            modifier = Modifier.padding(start = 8.dp),
        )

        TrackOverflowMenu(
            onAddToPlaylistClick = onAddToPlaylistClick,
            onPlayNextClick = onPlayNextClick,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun TrackFavoriteButton(
    isFavorited: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (isFavorited) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = stringResource(
                if (isFavorited) R.string.track_unfavorite_content_description
                else R.string.track_favorite_content_description,
            ),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TrackOverflowMenu(
    onAddToPlaylistClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (showMenu, setShowMenu) = remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { setShowMenu(true) }) {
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

// Previews

private fun previewTrack(id: Long, title: String, artist: String, durationMs: Long) = Track(
    id = id,
    title = title,
    artist = artist,
    artistId = 10 + id,
    album = "Album $id",
    albumId = 100 + id,
    durationMs = durationMs,
    trackNumber = id.toInt(),
    dateAddedSeconds = 1234567890 + id,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/${100 + id}"),
)

private val previewTracks = listOf(
    previewTrack(1, "Song Title One", "Artist Name", 225_000),
    previewTrack(2, "Another Song", "Different Artist", 180_000),
    previewTrack(3, "Yet Another Track", "Yet Another Artist", 300_000),
)

private val previewAlbums = (1L..5L).map { id ->
    Album(
        id = id,
        title = "Album Title Number $id",
        artist = "Artist $id",
        artistId = id,
        trackCount = 10,
        albumArtUri = Uri.parse("content://media/external/audio/albumart/$id"),
        representativeTrackId = id,
        representativeTrackUri = Uri.parse("content://media/external/audio/media/$id"),
    )
}

private val previewArtists = (1L..4L).map { id ->
    Artist(
        id = id,
        name = "Artist Number $id",
        trackCount = (id * 6).toInt(),
        albumCount = id.toInt(),
        representativeTrackId = id,
        representativeTrackUri = Uri.parse("content://media/external/audio/media/$id"),
    )
}

@Composable
private fun LibraryPreview(
    state: LibraryUiState,
    tab: LibraryTab = LibraryTab.TRACKS,
    albums: CollectionUiState<Album> = CollectionUiState.Loaded(previewAlbums),
    artists: CollectionUiState<Artist> = CollectionUiState.Loaded(previewArtists),
) {
    SonataTheme {
        LibraryScreen(
            state = state,
            albumsState = MutableStateFlow(albums),
            artistsState = MutableStateFlow(artists),
            onTrackClick = {},
            header = { Text("Library") },
            initialTab = tab,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenLoadingPreview() = LibraryPreview(LibraryUiState.Loading)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenEmptyPreview() = LibraryPreview(LibraryUiState.Loaded(emptyList(), emptySet()))

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenEmptyFavoritesPreview() =
    LibraryPreview(LibraryUiState.Loaded(emptyList(), emptySet(), favoritesOnly = true))

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenLoadedPreview() =
    LibraryPreview(LibraryUiState.Loaded(previewTracks, favoriteTrackIds = setOf(1L, 3L)))

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenFilteredPreview() = LibraryPreview(
    LibraryUiState.Loaded(
        previewTracks,
        favoriteTrackIds = setOf(1L, 3L),
        sortOrder = SortOrder.DATE_ADDED,
        favoritesOnly = true,
    ),
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenAlbumsPreview() =
    LibraryPreview(LibraryUiState.Loaded(previewTracks), tab = LibraryTab.ALBUMS)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenArtistsPreview() =
    LibraryPreview(LibraryUiState.Loaded(previewTracks), tab = LibraryTab.ARTISTS)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenAlbumsLoadingPreview() = LibraryPreview(
    LibraryUiState.Loaded(previewTracks),
    tab = LibraryTab.ALBUMS,
    albums = CollectionUiState.Loading,
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenAlbumsEmptyPreview() = LibraryPreview(
    LibraryUiState.Loaded(previewTracks),
    tab = LibraryTab.ALBUMS,
    albums = CollectionUiState.Loaded(emptyList()),
)
