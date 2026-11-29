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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.common.RowIntroGate
import com.fadhli.sonata.ui.common.rememberRowIntroGate
import com.fadhli.sonata.ui.common.rowFadeUp
import java.time.LocalDate
import kotlinx.coroutines.launch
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
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.LedgerTrackRow
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.sheets.SortFilterSheet
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Library screen with five sub-tabs under the header: Tracks, Albums, Artists, Genres, Folders
 * (see [LibrarySubTabRow]). The selected tab is plain saveable state that
 * starts on Tracks on every fresh entry; it is not persisted anywhere.
 *
 * - Tracks: the sort / filter entry point (the sort icon on the sub-tab row, or [LibraryFilterLine] under it once something is active) and a ledger of
 *   track rows (dashed dividers, press stamp). Each row is clickable to play,
 *   with a heart to favorite and an overflow menu.
 *   - [LibraryUiState.Loading]: centered [LoadingIndicator] with the "scanning your library…" caption.
 *   - [LibraryUiState.Loaded] with an empty list: [EmptyState], branched on whether a filter
 *     is on ([LibraryUiState.Loaded.favoritesOnly] or [LibraryUiState.Loaded.minRating]): no tracks
 *     on the device, or the filter matching nothing.
 * - Most played: when [mostPlayed] has tracks and favorites-only is off, a quick-access strip heads the list ([MostPlayedRow]).
 * - On this day: under it, when [onThisDay] has tracks and the same filters allow it ([OnThisDayRow], i57). Nothing is drawn when empty.
 * - Albums: [AlbumsGrid]; Artists: [ArtistsList]; Genres: [GenresList] (i54-a); Folders: [FoldersList] (i54-b).
 *   Each collects its own flow only while its tab is showing, so a tab that is not open costs nothing.
 *   [onAlbumClick], [onArtistClick], [onGenreClick] and [onFolderClick] open the detail screens.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    albumsState: StateFlow<CollectionUiState<Album>>,
    artistsState: StateFlow<CollectionUiState<Artist>>,
    genresState: StateFlow<CollectionUiState<Genre>>,
    foldersState: StateFlow<CollectionUiState<Folder>>,
    onTrackClick: (index: Int) -> Unit,
    onTrackOverflowClick: (index: Int) -> Unit = {},
    onFavoritesOnlyChange: (Boolean) -> Unit = {},
    onSortFilterApply: (SortOrder, SortDirection, Boolean, Int?) -> Unit = { _, _, _, _ -> },
    /** Starts a manual library rescan (i14); the empty states and the Sort & Filter sheet offer it. */
    onRescan: () -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    onGenreClick: (Genre) -> Unit = {},
    onFolderClick: (Folder) -> Unit = {},
    mostPlayed: List<Track> = emptyList(),
    onMostPlayedClick: (index: Int) -> Unit = {},
    /** Songs listened to around today's date in earlier years (i57); the strip is hidden when empty. */
    onThisDay: List<Track> = emptyList(),
    today: LocalDate = LocalDate.now(),
    onOnThisDayClick: (index: Int) -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    initialTab: LibraryTab = LibraryTab.TRACKS,
) {
    // The pager owns the selected tab (its state is saveable); tapping a tab animates it, swiping updates the row.
    val pagerState = rememberPagerState(initialPage = initialTab.ordinal) { LibraryTab.entries.size }
    val selectedTab = LibraryTab.entries[pagerState.currentPage]
    val pagerScope = rememberCoroutineScope()
    val animationsEnabled = rememberAnimationsEnabled()
    // First-load row intro for the Tracks list (Motion.kt); closed after the first frame.
    val tracksRowIntro = rememberRowIntroGate()
    // Hoisted above the tab switch: each tab's list leaves composition when another tab is
    // selected, and its own state would be lost with it (back on Tracks you would be at the top).
    val tracksListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()
    val genresListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()

    // The Sort & Filter sheet is local UI state: it only reads the current choices and reports `apply`.
    var showSortSheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        header()

        val loaded = state as? LibraryUiState.Loaded
        // The rescan actions are disabled while a scan runs (the ViewModel also ignores a second call).
        val isRescanning = loaded?.isRescanning == true
        val sortIconInTabRow = selectedTab == LibraryTab.TRACKS && loaded != null &&
            !showEntryLine(loaded.favoritesOnly, loaded.sortOrder, loaded.sortDirection, loaded.minRating)
        LibrarySubTabRow(
            selected = selectedTab,
            onSelect = { tab ->
                pagerScope.launch {
                    if (animationsEnabled) pagerState.animateScrollToPage(tab.ordinal) else pagerState.scrollToPage(tab.ordinal)
                }
            },
            trailing = if (sortIconInTabRow && loaded != null) {
                {
                    SortIconButton(onClick = { showSortSheet = true })
                }
            } else {
                null
            },
        )

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            when (LibraryTab.entries[page]) {
                LibraryTab.TRACKS -> TracksTab(
                    state = state,
                    onTrackClick = onTrackClick,
                    onTrackOverflowClick = onTrackOverflowClick,
                    onFavoritesOnlyChange = onFavoritesOnlyChange,
                    onSortFilterApply = onSortFilterApply,
                    onOpenSort = { showSortSheet = true },
                    listState = tracksListState,
                    rowIntro = tracksRowIntro,
                    mostPlayed = mostPlayed,
                    onMostPlayedClick = onMostPlayedClick,
                    onThisDay = onThisDay,
                    today = today,
                    onOnThisDayClick = onOnThisDayClick,
                    isRescanning = isRescanning,
                    onRescan = onRescan,
                )
                LibraryTab.ALBUMS -> {
                    val albums by albumsState.collectAsStateWithLifecycle()
                    when (val current = albums) {
                        is CollectionUiState.Loading -> LibraryLoading()
                        is CollectionUiState.Loaded -> if (current.items.isEmpty()) {
                            EmptyState(
                                icon = SonataIcons.FolderOff,
                                title = stringResource(R.string.library_albums_empty_title),
                                body = stringResource(R.string.library_albums_empty_body),
                                actionLabel = stringResource(R.string.library_rescan_action),
                                onAction = onRescan,
                                actionEnabled = !isRescanning,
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
                                icon = SonataIcons.FolderOff,
                                title = stringResource(R.string.library_artists_empty_title),
                                body = stringResource(R.string.library_artists_empty_body),
                                actionLabel = stringResource(R.string.library_rescan_action),
                                onAction = onRescan,
                                actionEnabled = !isRescanning,
                            )
                        } else {
                            ArtistsList(artists = current.items, onArtistClick = onArtistClick, listState = artistsListState)
                        }
                    }
                }
                LibraryTab.GENRES -> {
                    val genres by genresState.collectAsStateWithLifecycle()
                    when (val current = genres) {
                        is CollectionUiState.Loading -> LibraryLoading()
                        is CollectionUiState.Loaded -> if (current.items.isEmpty()) {
                            EmptyState(
                                icon = SonataIcons.FolderOff,
                                title = stringResource(R.string.library_genres_empty_title),
                                body = stringResource(R.string.library_genres_empty_body),
                                actionLabel = stringResource(R.string.library_rescan_action),
                                onAction = onRescan,
                                actionEnabled = !isRescanning,
                            )
                        } else {
                            GenresList(genres = current.items, onGenreClick = onGenreClick, listState = genresListState)
                        }
                    }
                }
                LibraryTab.FOLDERS -> {
                    val folders by foldersState.collectAsStateWithLifecycle()
                    when (val current = folders) {
                        is CollectionUiState.Loading -> LibraryLoading()
                        is CollectionUiState.Loaded -> if (current.items.isEmpty()) {
                            EmptyState(
                                icon = SonataIcons.FolderOff,
                                title = stringResource(R.string.library_folders_empty_title),
                                body = stringResource(R.string.library_folders_empty_body),
                                actionLabel = stringResource(R.string.library_rescan_action),
                                onAction = onRescan,
                                actionEnabled = !isRescanning,
                            )
                        } else {
                            FoldersList(folders = current.items, onFolderClick = onFolderClick, listState = foldersListState)
                        }
                    }
                }
            }
        }

        if (showSortSheet && loaded != null) {
            SortFilterSheet(
                sortOrder = loaded.sortOrder,
                direction = loaded.sortDirection,
                favoritesOnly = loaded.favoritesOnly,
                minRating = loaded.minRating,
                onApply = onSortFilterApply,
                onDismiss = { showSortSheet = false },
                isRescanning = isRescanning,
                onRescan = onRescan,
            )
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
    onTrackOverflowClick: (index: Int) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onSortFilterApply: (SortOrder, SortDirection, Boolean, Int?) -> Unit,
    onOpenSort: () -> Unit,
    listState: LazyListState,
    rowIntro: RowIntroGate,
    mostPlayed: List<Track>,
    onMostPlayedClick: (index: Int) -> Unit,
    onThisDay: List<Track>,
    today: LocalDate,
    onOnThisDayClick: (index: Int) -> Unit,
    isRescanning: Boolean,
    onRescan: () -> Unit,
) {
    when (state) {
        is LibraryUiState.Loading -> LibraryLoading()

        is LibraryUiState.Loaded -> {
            // Nothing active: the sort icon is in the sub-tab row above, so no row here at all.
            if (showEntryLine(state.favoritesOnly, state.sortOrder, state.sortDirection, state.minRating)) {
                LibraryFilterLine(
                    sortOrder = state.sortOrder,
                    sortDirection = state.sortDirection,
                    favoritesOnly = state.favoritesOnly,
                    onOpenSort = onOpenSort,
                    onFavoritesOnlyChange = onFavoritesOnlyChange,
                    minRating = state.minRating,
                )
            }
            if (state.tracks.isEmpty()) {
                if (state.favoritesOnly || state.minRating != null) {
                    EmptyState(
                        icon = SonataIcons.Filter,
                        title = stringResource(R.string.library_empty_filtered_title),
                        body = stringResource(R.string.library_empty_filtered_body),
                        actionLabel = stringResource(R.string.library_empty_filtered_button),
                        onAction = {
                            // "show all tracks" clears the filter: the minimum rating goes too, which the
                            // favorites-only toggle cannot do. The sort stays either way.
                            if (state.minRating != null) {
                                onSortFilterApply(state.sortOrder, state.sortDirection, false, null)
                            } else {
                                onFavoritesOnlyChange(false)
                            }
                        },
                    )
                } else {
                    EmptyState(
                        icon = SonataIcons.FolderOff,
                        title = stringResource(R.string.library_empty_title),
                        body = stringResource(R.string.library_empty_body),
                        actionLabel = stringResource(R.string.library_rescan_action),
                        onAction = onRescan,
                        actionEnabled = !isRescanning,
                    )
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    if (showsMostPlayedRow(mostPlayed, state.favoritesOnly, state.minRating)) {
                        item(key = "most-played") {
                            MostPlayedRow(tracks = mostPlayed, onTrackClick = onMostPlayedClick)
                        }
                    }
                    if (showsOnThisDayRow(onThisDay, state.favoritesOnly, state.minRating)) {
                        item(key = "on-this-day") {
                            val dateLabel = remember { onThisDayDateLabel(today) }
                            OnThisDayRow(tracks = onThisDay, onTrackClick = onOnThisDayClick, dateLabel = dateLabel)
                        }
                    }
                    itemsIndexed(
                        items = state.tracks,
                        key = { _, track -> track.id },
                    ) { index, track ->
                        LedgerTrackRow(
                            track = track,
                            showDivider = showsDividerAfter(index, state.tracks.size),
                            onClick = { onTrackClick(index) },
                            onOverflowClick = { onTrackOverflowClick(index) },
                            isFavorite = track.id in state.favoriteTrackIds,
                            modifier = Modifier.rowFadeUp(index, rowIntro),
                        )
                    }
                }
            }
        }
    }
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

private val previewFolders = listOf(
    Folder(id = 1L, path = "Music/", name = "Music", parentPath = "", trackCount = 14, durationMs = 3_600_000, representativeTrackId = 1L, representativeTrackUri = Uri.parse("content://media/external/audio/media/1")),
    Folder(id = 2L, path = "Music/Ambient/Long Sessions/Disc 2/", name = "Disc 2", parentPath = "Music/Ambient/Long Sessions/", trackCount = 9, durationMs = 2_100_000, representativeTrackId = 2L, representativeTrackUri = Uri.parse("content://media/external/audio/media/2")),
)

private val previewGenres = listOf(
    Genre(id = 1L, name = "Ambient", trackCount = 12, representativeTrackId = 1L, representativeTrackUri = Uri.parse("content://media/external/audio/media/1")),
    Genre(id = 2L, name = "Rock", trackCount = 31, representativeTrackId = 2L, representativeTrackUri = Uri.parse("content://media/external/audio/media/2")),
    Genre(id = NO_GENRE_ID, name = null, trackCount = 2, representativeTrackId = 3L, representativeTrackUri = Uri.parse("content://media/external/audio/media/3")),
)

@Composable
private fun LibraryPreview(
    state: LibraryUiState,
    tab: LibraryTab = LibraryTab.TRACKS,
    albums: CollectionUiState<Album> = CollectionUiState.Loaded(previewAlbums),
    artists: CollectionUiState<Artist> = CollectionUiState.Loaded(previewArtists),
    genres: CollectionUiState<Genre> = CollectionUiState.Loaded(previewGenres),
    folders: CollectionUiState<Folder> = CollectionUiState.Loaded(previewFolders),
) {
    SonataTheme {
        LibraryScreen(
            state = state,
            albumsState = MutableStateFlow(albums),
            artistsState = MutableStateFlow(artists),
            genresState = MutableStateFlow(genres),
            foldersState = MutableStateFlow(folders),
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
private fun LibraryScreenGenresPreview() =
    LibraryPreview(LibraryUiState.Loaded(previewTracks), tab = LibraryTab.GENRES)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryScreenFoldersPreview() =
    LibraryPreview(LibraryUiState.Loaded(previewTracks), tab = LibraryTab.FOLDERS)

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
