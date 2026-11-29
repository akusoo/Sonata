package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.fadhli.sonata.R
import com.fadhli.sonata.data.library.TrackDetails
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.screenshot.ScreenshotFixtures.albums
import com.fadhli.sonata.screenshot.ScreenshotFixtures.artists
import com.fadhli.sonata.screenshot.ScreenshotFixtures.folders
import com.fadhli.sonata.screenshot.ScreenshotFixtures.genres
import com.fadhli.sonata.screenshot.ScreenshotFixtures.playback
import com.fadhli.sonata.screenshot.ScreenshotFixtures.tracks
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.detail.AlbumDetailScreen
import com.fadhli.sonata.ui.detail.AlbumDetailUiState
import com.fadhli.sonata.ui.detail.FolderDetailScreen
import com.fadhli.sonata.ui.detail.FolderDetailUiState
import com.fadhli.sonata.ui.detail.GenreDetailScreen
import com.fadhli.sonata.ui.detail.GenreDetailUiState
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.library.CollectionUiState
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibrarySubTabRow
import com.fadhli.sonata.ui.library.SortIconButton
import com.fadhli.sonata.ui.library.LibraryTab
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortOrder
import com.fadhli.sonata.ui.navigation.ROUTE_LIBRARY
import com.fadhli.sonata.ui.navigation.ROUTE_EXCLUDED_FOLDERS
import com.fadhli.sonata.ui.navigation.ROUTE_LICENSES
import com.fadhli.sonata.ui.navigation.ROUTE_SETTINGS
import com.fadhli.sonata.ui.navigation.ROUTE_NOW_PLAYING
import com.fadhli.sonata.ui.navigation.ROUTE_STATS
import com.fadhli.sonata.ui.navigation.licenseTextRoute
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.nowplaying.MiniPlayer
import com.fadhli.sonata.ui.nowplaying.NowPlayingScreen
import com.fadhli.sonata.ui.nowplaying.NowPlayingUiState
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.queue.QueueScreen
import com.fadhli.sonata.ui.search.SearchScreen
import com.fadhli.sonata.ui.search.SearchUiState
import com.fadhli.sonata.ui.settings.AppVersion
import com.fadhli.sonata.ui.settings.ExcludedFolderRow
import com.fadhli.sonata.ui.settings.ExcludedFoldersScreen
import com.fadhli.sonata.ui.settings.ExcludedFoldersUiState
import com.fadhli.sonata.ui.settings.LicenseTextScreen
import com.fadhli.sonata.ui.settings.LicenseTextUiState
import com.fadhli.sonata.ui.settings.LicensesScreen
import com.fadhli.sonata.ui.settings.OpenSourceLicenses
import com.fadhli.sonata.ui.settings.SettingsScreen
import com.fadhli.sonata.ui.settings.SettingsUiState
import com.fadhli.sonata.ui.settings.buildSettingsSections
import com.fadhli.sonata.ui.stats.StatsScreen
import com.fadhli.sonata.ui.stats.StatsUiState
import com.fadhli.sonata.ui.sheets.MinimumLengthSheet
import com.fadhli.sonata.ui.sheets.SmartShuffleSheet
import com.fadhli.sonata.ui.sheets.SortFilterSheet
import com.fadhli.sonata.ui.sheets.TrackInfoSheet
import com.fadhli.sonata.ui.sheets.TrackOverflowSheet
import com.fadhli.sonata.ui.sheets.VolumeNormalizationSheet
import com.fadhli.sonata.ui.theme.SonataTheme
import android.content.Context
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * JVM screenshot tests (Roborazzi + Robolectric native graphics): the sessions' eyes.
 *
 * Baselines live in `app/src/test/screenshots/`. Record with
 * `./gradlew recordRoborazziDebug`, check with `./gradlew verifyRoborazziDebug`.
 * Phone size 390x844dp, default font scale unless the name says otherwise.
 * The clock is paused so animations (equalizer bars, sheet slide-in) sit on a
 * deterministic frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    private fun shoot(name: String, fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SonataTheme(darkTheme = darkTheme) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        // The app's Surface supplies the content color; mirror it for dark only so light baselines stay put.
                        if (darkTheme) {
                            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
                        } else {
                            content()
                        }
                    }
                }
            }
        }
        // Fixed virtual time so the sheet slide-in has landed and loops sit on one frame.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private fun library(
        state: LibraryUiState,
        tab: LibraryTab = LibraryTab.TRACKS,
        mostPlayed: List<Track> = emptyList(),
        onThisDay: List<Track> = emptyList(),
    ): @Composable () -> Unit = {
        LibraryScreen(
            state = state,
            albumsState = MutableStateFlow(CollectionUiState.Loaded(albums)),
            artistsState = MutableStateFlow(CollectionUiState.Loaded(artists)),
            genresState = MutableStateFlow(CollectionUiState.Loaded(genres)),
            foldersState = MutableStateFlow(CollectionUiState.Loaded(folders)),
            onTrackClick = {},
            header = { Text("Library", Modifier.padding(16.dp)) },
            initialTab = tab,
            mostPlayed = mostPlayed,
            onThisDay = onThisDay,
            today = java.time.LocalDate.of(2026, 11, 29),
        )
    }

    @Test
    fun library_tracks() = shoot("library_tracks", content = library(LibraryUiState.Loaded(tracks, setOf(1L, 3L))))

    @Test
    fun library_tracks_mostPlayed() = shoot(
        "library_tracks_most_played",
        content = library(LibraryUiState.Loaded(tracks, setOf(1L, 3L)), mostPlayed = listOf(tracks[3], tracks[0], tracks[4], tracks[2], tracks[1])),
    )

    // Both quick-access strips: "most played" over "on this day" (fixture listens, test-only data).
    @Test
    fun library_tracks_mostPlayed_onThisDay() = shoot(
        "library_tracks_most_played_on_this_day",
        content = library(
            LibraryUiState.Loaded(tracks, setOf(1L, 3L)),
            mostPlayed = listOf(tracks[3], tracks[0], tracks[4], tracks[2], tracks[1]),
            onThisDay = listOf(tracks[1], tracks[4], tracks[0]),
        ),
    )

    @Test
    fun library_tracks_empty_rescan() =
        shoot("library_tracks_empty_rescan", content = library(LibraryUiState.Loaded(emptyList())))

    @Test
    fun library_albums() = shoot("library_albums", content = library(LibraryUiState.Loaded(tracks), LibraryTab.ALBUMS))

    @Test
    fun library_artists() = shoot("library_artists", content = library(LibraryUiState.Loaded(tracks), LibraryTab.ARTISTS))

    @Test
    fun library_genres() = shoot("library_genres", content = library(LibraryUiState.Loaded(tracks), LibraryTab.GENRES))

    // 1.3x font: four labels plus the sort icon no longer fit in 390dp. The row scrolls, the sort icon stays
    // pinned, and GENRES (opened here) is scrolled into view.
    @Test
    fun library_genres_fontScale1_3() = shoot(
        "library_genres_font1_3",
        fontScale = 1.3f,
        content = library(LibraryUiState.Loaded(tracks), LibraryTab.GENRES),
    )

    // The row alone, with the sort icon, and GENRES selected by a programmatic select (not a tap), so the row
    // itself must scroll GENRES into view at 1.3x; the sort icon stays pinned and the underline follows the label.
    @Test
    fun libraryTabRow_programmaticSelectGenres_fontScale1_3() = shoot(
        "library_tab_row_genres_revealed_font1_3",
        fontScale = 1.3f,
    ) {
        var selected by remember { mutableStateOf(LibraryTab.TRACKS) }
        LaunchedEffect(Unit) { selected = LibraryTab.GENRES }
        LibrarySubTabRow(
            selected = selected,
            onSelect = { selected = it },
            trailing = { SortIconButton(onClick = {}) },
        )
    }

    @Test
    fun library_tracks_fontScale1_3() = shoot(
        "library_tracks_font1_3",
        fontScale = 1.3f,
        content = library(LibraryUiState.Loaded(tracks, setOf(1L, 3L))),
    )

    // i54-b: the Folders tab. The long nested path's parent is ellipsized at the start, its end (and the count) stay.
    @Test
    fun library_folders() = shoot("library_folders", content = library(LibraryUiState.Loaded(tracks), LibraryTab.FOLDERS))

    @Test
    fun library_folders_fontScale1_3() = shoot(
        "library_folders_font1_3",
        fontScale = 1.3f,
        content = library(LibraryUiState.Loaded(tracks), LibraryTab.FOLDERS),
    )

    @Test
    fun folderDetail_withFavorite() = shoot("folder_detail_with_favorite") {
        FolderDetailScreen(
            state = FolderDetailUiState.Loaded(
                folder = folders[3],
                tracks = tracks.take(4),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {},
            onShuffle = {},
            onTrackClick = {},
            onTrackOverflowClick = {},
            onNotFound = {},
            header = { Text("Folder", Modifier.padding(16.dp)) },
        )
    }

    @Test
    fun genreDetail_withFavorite() = shoot("genre_detail_with_favorite") {
        GenreDetailScreen(
            state = GenreDetailUiState.Loaded(
                genre = genres[3],
                tracks = tracks.take(4),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {},
            onShuffle = {},
            onTrackClick = {},
            onTrackOverflowClick = {},
            onNotFound = {},
            header = { Text("Genre", Modifier.padding(16.dp)) },
        )
    }

    @Test
    fun search_withResults() = shoot("search_with_results") {
        SearchScreen(
            state = SearchUiState.Loaded(
                query = "a",
                results = tracks.take(4),
                favoriteTrackIds = setOf(2L),
                artistResults = artists.take(2),
                albumResults = albums.take(2),
            ),
            onTrackClick = {},
            onTrackOverflowClick = {},
            header = { Text("Search", Modifier.padding(16.dp)) },
        )
    }

    @Test
    fun albumDetail_withFavorite() = shoot("album_detail_with_favorite") {
        AlbumDetailScreen(
            state = AlbumDetailUiState.Loaded(
                album = albums.first(),
                tracks = tracks.take(4),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {},
            onShuffle = {},
            onTrackClick = {},
            onNotFound = {},
            header = { Text("Album", Modifier.padding(16.dp)) },
        )
    }

    private fun nowPlaying(isPlaying: Boolean) = @Composable {
        NowPlayingScreen(
            state = NowPlayingUiState(
                playback = playback("Song Title", "Artist Name", isPlaying),
                isCurrentTrackFavorite = true,
            ),
            onPlayPauseClick = {},
            onSkipNextClick = {},
            onSkipPreviousClick = {},
            onSeek = {},
            onShuffleClick = {},
            onRepeatClick = {},
            onToggleFavoriteClick = {},
            // The top bar the app gives it (back link at the left; the "Now playing" label sits at the right).
            header = {
                RouteHeader(
                    route = ROUTE_NOW_PLAYING,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun nowPlaying_playing() = shoot("now_playing_playing", content = nowPlaying(true))

    @Test
    fun nowPlaying_paused() = shoot("now_playing_paused", content = nowPlaying(false))

    @Test
    fun nowPlaying_playing_fontScale1_3() = shoot("now_playing_playing_font1_3", fontScale = 1.3f, content = nowPlaying(true))

    @Test
    fun queue_history_above_now_playing() = shoot("queue_history_above_now_playing") {
        fun item(id: Long) = QueueItem(trackId = id, title = "Song Number $id", artist = "Artist $id", album = "Album", artworkUri = null)
        QueueScreen(
            state = PlaybackUiState(
                isConnected = true,
                isPlaying = true,
                currentMediaItemIndex = 0,
                queue = (11L..16L).map(::item),
                // Most recent first: 10 was played just before the current track.
                history = (10L downTo 1L).map(::item),
            ),
            onQueueItemClick = {},
            onReorder = { _, _ -> },
            onRemove = {},
        )
    }

    private fun miniPlayer(title: String, artist: String) = @Composable {
        Box(Modifier.padding(top = 24.dp)) {
            MiniPlayer(
                state = playback(title, artist, isPlaying = true),
                onPlayPauseClick = {},
                onClick = {},
                onSkipNextClick = {},
                onSkipPreviousClick = {},
            )
        }
    }

    @Test
    fun miniPlayer_shortTitle() = shoot("mini_player_short_title", content = miniPlayer("Song Title", "Artist Name"))

    @Test
    fun miniPlayer_longTitle() = shoot(
        "mini_player_long_title",
        content = miniPlayer("A Very Long Song Title That Definitely Should Ellipsize", "An Artist With A Long Name Too"),
    )

    /** The overflow sheet of an unrated track (i66-a): the rating row is all outlined stars. */
    @Test
    fun sheet_trackOverflow() = shoot("sheet_track_overflow", content = trackOverflow(rating = null))

    /** The same sheet with the track rated 3 of 5: the first three stars filled, a 2dp accent line under them. */
    @Test
    fun sheet_trackOverflow_rated3() = shoot("sheet_track_overflow_rated3", content = trackOverflow(rating = 3))

    private fun trackOverflow(rating: Int?) = @Composable {
        val track: Track = tracks.first()
        TrackOverflowSheet(
            track = track,
            isFavorite = true,
            rating = rating,
            onRate = {},
            onPlayNext = {},
            onAddToQueue = {},
            onAddToPlaylist = {},
            onToggleFavorite = {},
            onGoToAlbum = {},
            onGoToArtist = {},
            onTrackInfo = {},
            onDismiss = {},
        )
    }

    /** The track info sheet with the file read and the track rated 4 of 5 (i66-a): the rating row under the hero line. */
    private fun trackInfoRated(): @Composable () -> Unit = {
        TrackInfoSheet(
            details = TrackDetails(
                trackId = 1L,
                mimeType = "audio/flac",
                bitrateBps = null,
                sampleRateHz = 44_100,
                sizeBytes = 31_457_280L,
                dateAddedSeconds = 1_234_567_891L,
                path = "/storage/emulated/0/Music/Artist Name/Song Title One.flac",
            ),
            rating = 4,
            onRate = {},
            onDismiss = {},
        )
    }

    @Test
    fun sheet_trackInfo_rated() = shoot("sheet_track_info_rated", content = trackInfoRated())

    @Test
    fun sheet_sortFilter_rescan() = shoot("sheet_sort_filter_rescan") {
        SortFilterSheet(
            sortOrder = SortOrder.TITLE,
            direction = SortDirection.DEFAULT,
            favoritesOnly = false,
            onApply = { _, _, _, _ -> },
            onDismiss = {},
            onRescan = {},
        )
    }

    // i66-b: the rating sort and a minimum rating of 3 selected (the Filter row's one selected choice).
    @Test
    fun sheet_sortFilter_ratingMin3() = shoot("sheet_sort_filter_rating_min3") {
        SortFilterSheet(
            sortOrder = SortOrder.RATING,
            direction = SortDirection.DEFAULT,
            favoritesOnly = false,
            minRating = 3,
            onApply = { _, _, _, _ -> },
            onDismiss = {},
            onRescan = {},
        )
    }

    @Test
    fun emptyState() = shoot("empty_state") {
        EmptyState(
            icon = SonataIcons.FolderOff,
            title = "No music found",
            body = "Put some MP3s on this phone and they will show up here.",
        )
    }

    @Test
    fun library_header_settingsLink() = shoot("library_header_settings_link") {
        RouteHeader(
            route = ROUTE_LIBRARY,
            onTabClick = {},
            onSearchClick = {},
            onBackClick = {},
            onSettingsClick = {},
        )
    }

    private fun settingsHome(): @Composable () -> Unit = {
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
                ),
            ),
            isRescanning = false,
            onRescan = {},
            onLicensesClick = {},
            header = {
                RouteHeader(
                    route = ROUTE_SETTINGS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun settings_screen() = shoot("settings_screen", content = settingsHome())

    @Test
    fun settings_screen_libraryFilter() = shoot("settings_screen_library_filter") {
        // A non-default filter: the minimum length value and the folder count on the right of the two new rows.
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
                    minDurationSeconds = 60,
                    excludedFolderCount = 2,
                ),
            ),
            isRescanning = false,
            onRescan = {},
            onLicensesClick = {},
            header = {
                RouteHeader(
                    route = ROUTE_SETTINGS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun settings_minimumLengthSheet() = shoot("settings_minimum_length_sheet") {
        MinimumLengthSheet(selectedSeconds = 30, onSelect = {}, onDismiss = {})
    }

    @Test
    fun settings_volumeNormalizationSheet() = shoot("settings_volume_normalization_sheet") {
        VolumeNormalizationSheet(selectedMode = ReplayGainMode.ALBUM, onSelect = {}, onDismiss = {})
    }

    // i67-b: the smart shuffle "how similar" sheet at its default level (balanced, the one in effect).
    @Test
    fun settings_smartShuffleSheet() = shoot("settings_smart_shuffle_sheet") {
        SmartShuffleSheet(selected = SmartShuffleSimilarity.BALANCED, onSelect = {}, onDismiss = {})
    }

    private val excludedFolderRows = listOf(
        ExcludedFolderRow(folder = "", songCount = 2, isExcluded = false, canExclude = false),
        ExcludedFolderRow(folder = "Download/", songCount = 1, isExcluded = false, canExclude = true),
        ExcludedFolderRow(folder = "Music/Rec/", songCount = 14, isExcluded = true, canExclude = true),
        ExcludedFolderRow(folder = "Podcasts/", songCount = 3, isExcluded = false, canExclude = true),
    )

    @Test
    fun excludedFolders_list() = shoot("excluded_folders_list") {
        ExcludedFoldersScreen(
            state = ExcludedFoldersUiState.Loaded(excludedFolderRows),
            onFolderExcludedChange = { _, _ -> },
            header = {
                RouteHeader(
                    route = ROUTE_EXCLUDED_FOLDERS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun excludedFolders_empty() = shoot("excluded_folders_empty") {
        ExcludedFoldersScreen(
            state = ExcludedFoldersUiState.Loaded(emptyList()),
            onFolderExcludedChange = { _, _ -> },
            header = {
                RouteHeader(
                    route = ROUTE_EXCLUDED_FOLDERS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun licenses_list() = shoot("licenses_list") {
        LicensesScreen(
            entries = OpenSourceLicenses.entries,
            onEntryClick = {},
            header = {
                RouteHeader(
                    route = ROUTE_LICENSES,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun licenseText_apache() {
        // Read the bundled text here, outside composition; the composable only draws what it is given.
        val apacheText = ApplicationProvider.getApplicationContext<Context>().resources
            .openRawResource(R.raw.apache_2_0).bufferedReader().use { it.readText() }
        shoot("license_text_apache") {
            LicenseTextScreen(
                licenseName = "Apache License 2.0",
                state = LicenseTextUiState.Loaded(apacheText),
                header = {
                    RouteHeader(
                        route = licenseTextRoute("apache_2_0"),
                        onTabClick = {},
                        onSearchClick = {},
                        onBackClick = {},
                    )
                },
            )
        }
    }

    @Test
    fun dialog_confirmation() = shoot("dialog_confirmation") {
        ConfirmationDialog(
            title = "Delete playlist?",
            body = "This cannot be undone.",
            dismissLabel = "Cancel",
            confirmLabel = "Delete",
            onDismissRequest = {},
            onConfirm = {},
            destructive = true,
        )
    }

    /** The stats page (i59-b), under its own header (back to Settings). */
    private fun stats(
        state: StatsUiState,
        today: LocalDate = LocalDate.of(2026, 10, 26),
    ): @Composable () -> Unit = {
        StatsScreen(
            state = state,
            today = today,
            onRangeSelected = {},
            header = {
                RouteHeader(
                    route = ROUTE_STATS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun stats_edition_month_full() = shoot(
        "stats_edition_month_full",
        content = stats(StatsUiState.Loaded(StatsRange.MONTH, ScreenshotFixtures.statsMonthFull)),
    )

    @Test
    fun stats_edition_sparse() = shoot(
        "stats_edition_sparse",
        content = stats(StatsUiState.Loaded(StatsRange.MONTH, ScreenshotFixtures.statsSparse)),
    )

    @Test
    fun stats_edition_empty_week() = shoot(
        "stats_edition_empty_week",
        content = stats(StatsUiState.Empty(StatsRange.WEEK)),
    )

    @Test
    fun stats_edition_fontScale1_3() = shoot(
        "stats_edition_fontScale1_3",
        fontScale = 1.3f,
        content = stats(StatsUiState.Loaded(StatsRange.MONTH, ScreenshotFixtures.statsMonthFull)),
    )

    // i125-b: dark variants of the five dark boards (Library, Now Playing, a sheet, Settings; Lists is in
    // AutoCollectionScreenshotTest) and the halftone covers (Albums grid) in dark. Same content and capture rules.
    @Test
    fun library_tracks_dark() = shoot("library_tracks_dark", darkTheme = true, content = library(LibraryUiState.Loaded(tracks, setOf(1L, 3L))))

    @Test
    fun library_albums_halftone_dark() = shoot(
        "library_albums_halftone_dark",
        darkTheme = true,
        content = library(LibraryUiState.Loaded(tracks), LibraryTab.ALBUMS),
    )

    @Test
    fun nowPlaying_playing_dark() = shoot("now_playing_playing_dark", darkTheme = true, content = nowPlaying(true))

    @Test
    fun sheet_trackInfo_rated_dark() = shoot("sheet_track_info_rated_dark", darkTheme = true, content = trackInfoRated())

    @Test
    fun settings_screen_dark() = shoot("settings_screen_dark", darkTheme = true, content = settingsHome())

    // i125-d: the restyled sheets, dialog, snackbar and queue, in dark as well.
    private fun deletePlaylistDialog() = @Composable {
        ConfirmationDialog(
            title = "Delete \u201CLate Shift\u201D?",
            body = "The playlist and its order of 18 songs are removed from Lists. The audio files stay on your phone.",
            dismissLabel = "Cancel",
            confirmLabel = "Delete playlist",
            onDismissRequest = {},
            onConfirm = {},
            destructive = true,
        )
    }

    @Test
    fun dialog_deletePlaylist() = shoot("dialog_delete_playlist", content = deletePlaylistDialog())

    @Test
    fun dialog_deletePlaylist_dark() = shoot("dialog_delete_playlist_dark", darkTheme = true, content = deletePlaylistDialog())

    private fun albumDetailWithSnackbar() = @Composable {
        Box(Modifier.fillMaxSize()) {
            AlbumDetailScreen(
                state = AlbumDetailUiState.Loaded(
                    album = albums.first(),
                    tracks = tracks.take(4),
                    favoriteTrackIds = setOf(2L),
                ),
                onPlayAll = {},
                onShuffle = {},
                onTrackClick = {},
                onNotFound = {},
                header = { Text("Album", Modifier.padding(16.dp)) },
            )
            androidx.compose.foundation.layout.Column(Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) {
                com.fadhli.sonata.ui.common.SonataSnackbar(
                    message = "Playing next",
                    detail = "Paper Cranes",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                MiniPlayer(
                    state = playback("Song Title", "Artist Name", isPlaying = true),
                    onPlayPauseClick = {},
                    onClick = {},
                    onSkipNextClick = {},
                    onSkipPreviousClick = {},
                )
            }
        }
    }

    @Test
    fun albumDetail_withSnackbar() = shoot("album_detail_with_snackbar", content = albumDetailWithSnackbar())

    @Test
    fun albumDetail_withSnackbar_dark() = shoot("album_detail_with_snackbar_dark", darkTheme = true, content = albumDetailWithSnackbar())

    @Test
    fun sheet_trackOverflow_rated3_dark() = shoot("sheet_track_overflow_rated3_dark", darkTheme = true, content = trackOverflow(rating = 3))

    @Test
    fun sheet_sortFilter_ratingMin3_dark() = shoot("sheet_sort_filter_rating_min3_dark", darkTheme = true) {
        SortFilterSheet(
            sortOrder = SortOrder.RATING,
            direction = SortDirection.DEFAULT,
            favoritesOnly = true,
            minRating = 3,
            onApply = { _, _, _, _ -> },
            onDismiss = {},
            onRescan = {},
        )
    }

    @Test
    fun nowPlaying_paused_dark() = shoot("now_playing_paused_dark", darkTheme = true, content = nowPlaying(false))

    @Test
    fun queue_history_above_now_playing_dark() = shoot("queue_history_above_now_playing_dark", darkTheme = true) {
        fun item(id: Long) = QueueItem(trackId = id, title = "Song Number $id", artist = "Artist $id", album = "Album", artworkUri = null)
        QueueScreen(
            state = PlaybackUiState(
                isConnected = true,
                isPlaying = true,
                currentMediaItemIndex = 0,
                queue = (11L..16L).map(::item),
                history = (10L downTo 1L).map(::item),
            ),
            onQueueItemClick = {},
            onReorder = { _, _ -> },
            onRemove = {},
        )
    }

    @Test
    fun miniPlayer_shortTitle_dark() = shoot("mini_player_short_title_dark", darkTheme = true, content = miniPlayer("Song Title", "Artist Name"))
}
