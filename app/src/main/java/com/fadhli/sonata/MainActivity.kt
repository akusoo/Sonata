package com.fadhli.sonata

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fadhli.sonata.diagnostics.AndroidDeviceInfoProvider
import com.fadhli.sonata.ui.common.LocalOnlineArtTiles
import com.fadhli.sonata.ui.common.rememberSystemEqualizerAvailable
import com.fadhli.sonata.ui.crash.CrashReportDialog
import com.fadhli.sonata.ui.crash.CrashReportViewModel
import com.fadhli.sonata.ui.library.LibraryCollectionsViewModel
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.library.LibraryViewModel
import com.fadhli.sonata.ui.collection.AutoCollection
import com.fadhli.sonata.ui.collection.AutoCollectionScreen
import com.fadhli.sonata.ui.collection.AutoCollectionUiState
import com.fadhli.sonata.ui.collection.AutoCollectionViewModel
import com.fadhli.sonata.ui.detail.AlbumDetailScreen
import com.fadhli.sonata.ui.detail.AlbumDetailViewModel
import com.fadhli.sonata.ui.detail.ArtistDetailScreen
import com.fadhli.sonata.ui.detail.ArtistDetailViewModel
import com.fadhli.sonata.ui.detail.DetailPlayback
import com.fadhli.sonata.ui.detail.FolderDetailScreen
import com.fadhli.sonata.ui.detail.FolderDetailUiState
import com.fadhli.sonata.ui.detail.FolderDetailViewModel
import com.fadhli.sonata.ui.detail.GenreDetailScreen
import com.fadhli.sonata.ui.detail.GenreDetailUiState
import com.fadhli.sonata.ui.detail.GenreDetailViewModel
import com.fadhli.sonata.ui.navigation.ROUTE_ALBUM_DETAIL_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_ARTIST_DETAIL_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_FOLDER_DETAIL_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_GENRE_DETAIL_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_LIBRARY
import com.fadhli.sonata.ui.navigation.ROUTE_EXCLUDED_FOLDERS
import com.fadhli.sonata.ui.navigation.ROUTE_LICENSES
import com.fadhli.sonata.ui.navigation.ROUTE_LICENSE_TEXT_PATTERN
import com.fadhli.sonata.ui.navigation.licenseTextRoute
import com.fadhli.sonata.ui.common.Motion
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.navigation.ROUTE_NOW_PLAYING
import com.fadhli.sonata.ui.navigation.ROUTE_AUTO_COLLECTION_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_PLAYLISTS
import com.fadhli.sonata.ui.navigation.ROUTE_PLAYLIST_DETAIL_PATTERN
import com.fadhli.sonata.ui.navigation.ROUTE_QUEUE
import com.fadhli.sonata.ui.navigation.ROUTE_SEARCH
import com.fadhli.sonata.ui.navigation.ROUTE_SETTINGS
import com.fadhli.sonata.ui.navigation.ROUTE_STATS
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.navigation.albumDetailRoute
import com.fadhli.sonata.ui.navigation.artistDetailRoute
import com.fadhli.sonata.ui.navigation.autoCollectionRoute
import com.fadhli.sonata.ui.navigation.folderDetailRoute
import com.fadhli.sonata.ui.navigation.genreDetailRoute
import com.fadhli.sonata.ui.navigation.navTabAction
import com.fadhli.sonata.ui.navigation.navigateToSearch
import com.fadhli.sonata.ui.navigation.NavTabAction
import com.fadhli.sonata.ui.navigation.performNavTabAction
import com.fadhli.sonata.ui.navigation.playlistDetailRoute
import com.fadhli.sonata.ui.nowplaying.MiniPlayer
import com.fadhli.sonata.ui.nowplaying.NowPlayingScreen
import com.fadhli.sonata.ui.nowplaying.NowPlayingViewModel
import com.fadhli.sonata.ui.permission.LibraryPermissionScreen
import com.fadhli.sonata.ui.settings.BACKUP_MIME_TYPE
import com.fadhli.sonata.ui.settings.BACKUP_RESTORE_MIME_TYPES
import com.fadhli.sonata.ui.settings.BackupDialogHost
import com.fadhli.sonata.ui.settings.BackupViewModel
import com.fadhli.sonata.ui.settings.BackupViewModelFactory
import com.fadhli.sonata.ui.settings.text
import com.fadhli.sonata.ui.settings.LicenseTextScreen
import com.fadhli.sonata.ui.settings.LicenseTextViewModel
import com.fadhli.sonata.ui.settings.ExcludedFoldersScreen
import com.fadhli.sonata.ui.settings.ExcludedFoldersViewModel
import com.fadhli.sonata.ui.settings.LicensesScreen
import com.fadhli.sonata.ui.settings.OpenSourceLicenses
import com.fadhli.sonata.ui.settings.PackageVersionProvider
import com.fadhli.sonata.ui.settings.SettingsScreen
import com.fadhli.sonata.ui.settings.SettingsViewModel
import com.fadhli.sonata.ui.stats.StatsScreen
import com.fadhli.sonata.ui.stats.StatsViewModel
import com.fadhli.sonata.ui.permission.LibraryPermissionUiState
import com.fadhli.sonata.ui.permission.LibraryPermissionViewModel
import com.fadhli.sonata.ui.permission.SharedPrefsPermissionRequestTracker
import com.fadhli.sonata.ui.permission.libraryAudioPermission
import com.fadhli.sonata.ui.playlist.AddToPlaylistEvent
import com.fadhli.sonata.ui.playlist.M3U_EXPORT_MIME_TYPE
import com.fadhli.sonata.ui.playlist.M3U_IMPORT_MIME_TYPES
import com.fadhli.sonata.ui.playlist.M3uImportDialogHost
import com.fadhli.sonata.ui.playlist.M3uViewModel
import com.fadhli.sonata.ui.playlist.M3uViewModelFactory
import com.fadhli.sonata.ui.playlist.text
import com.fadhli.sonata.ui.common.SonataSnackbarHost
import com.fadhli.sonata.ui.sheets.BottomSheetFrame
import com.fadhli.sonata.ui.sheets.TrackInfoSheet
import com.fadhli.sonata.ui.sheets.TrackOverflowSheet
import com.fadhli.sonata.ui.library.SortFilterDraft
import com.fadhli.sonata.data.library.TrackDetails
import com.fadhli.sonata.data.library.primaryArtistId
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.ThemeMode
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import com.fadhli.sonata.ui.playlist.AddToPlaylistSheetContent
import com.fadhli.sonata.ui.playlist.AddToPlaylistViewModel
import com.fadhli.sonata.ui.playlist.PlaylistDetailScreen
import com.fadhli.sonata.ui.playlist.PlaylistDetailViewModel
import com.fadhli.sonata.ui.playlist.PlaylistsScreen
import com.fadhli.sonata.ui.playlist.PlaylistsViewModel
import com.fadhli.sonata.ui.queue.QueueScreen
import com.fadhli.sonata.ui.queue.QueueViewModel
import com.fadhli.sonata.ui.search.SearchScreen
import com.fadhli.sonata.ui.search.SearchUiState
import com.fadhli.sonata.ui.search.SearchViewModel
import com.fadhli.sonata.ui.theme.SonataTheme
import com.fadhli.sonata.ui.theme.resolveDarkTheme

/**
 * The Concept C header for [route] as a screen's `header` slot, wired to this
 * NavController. Library and Lists are lateral peers: tab taps go through the
 * tested [navTabAction] so the back stack never grows. [searchQuery] is only
 * used on Search (synchronous snapshot state, docs/CONVENTIONS.md).
 */
@Composable
private fun NavControllerHeader(
    route: String,
    navController: NavController,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
) {
    RouteHeader(
        route = route,
        onTabClick = { tab ->
            navController.performNavTabAction(navTabAction(navController.currentDestination?.route, tab))
        },
        onSearchClick = { navController.navigateToSearch() },
        onBackClick = { navController.popBackStack() },
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onSettingsClick = { navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true } },
    )
}

/**
 * Whether the persistent mini-player should render in the `Scaffold`'s
 * `bottomBar`. Pulled out as a pure function — real product logic (get it
 * wrong and the mini-player either overlays Now Playing or fails to appear,
 * both visible bugs) — rather than left as an inline boolean expression,
 * matching this codebase's existing precedent for this exact shape of
 * decision ([com.fadhli.sonata.ui.permission.LibraryPermissionUiState.resolve],
 * [com.fadhli.sonata.playback.shouldStopOnTaskRemoved]).
 *
 * Hidden on the Now Playing screen itself (redundant with the real thing), on
 * the Queue screen (it is inside the player context: the board has no
 * mini-player), and before anything has ever been loaded into the queue.
 */
internal fun shouldShowMiniPlayer(currentRoute: String?, hasCurrentTrack: Boolean): Boolean =
    currentRoute != ROUTE_NOW_PLAYING && currentRoute != ROUTE_QUEUE && hasCurrentTrack

/**
 * Bottom padding a screen gets under the `Scaffold`. Now Playing ignores the mini player's height
 * (only the system navigation bar counts): the bar is still animating out while Now Playing slides
 * in, and a padding that drops to the bare inset at the end made the art tile jump to full size.
 */
internal fun screenBottomPadding(route: String?, scaffoldBottom: Dp, navigationBarBottom: Dp): Dp =
    if (route == ROUTE_NOW_PLAYING) navigationBarBottom else scaffoldBottom

/** Status-bar inset from the `Scaffold`, applied by [screen] inside the animated layer. */
private val LocalScreenTopPadding = compositionLocalOf { 0.dp }

/**
 * Shared axis X offset for a screen push, as a fraction of the screen width (1/8). The incoming and outgoing
 * screens travel this far while they fade. Timing is [Motion.SCREEN_PUSH_MS].
 */
private const val SHARED_AXIS_OFFSET_DIVISOR = 8

/**
 * Screen push on the shared X axis: the screen slides in from the end (or start, for back) by a short offset
 * and fades in. With animations off it is a plain fade, kept at the navigation-compose default length.
 */
private fun sharedAxisEnter(fromEnd: Boolean, animate: Boolean): EnterTransition =
    if (animate) {
        slideInHorizontally(tween(Motion.SCREEN_PUSH_MS, easing = FastOutSlowInEasing)) {
            if (fromEnd) it / SHARED_AXIS_OFFSET_DIVISOR else -it / SHARED_AXIS_OFFSET_DIVISOR
        } + fadeIn(tween(Motion.SCREEN_PUSH_MS))
    } else {
        fadeIn(tween(NAV_DEFAULT_FADE_MS))
    }

/** The outgoing half of [sharedAxisEnter]: slides towards the start (or the end, for back) and fades out. */
private fun sharedAxisExit(toEnd: Boolean, animate: Boolean): ExitTransition =
    if (animate) {
        slideOutHorizontally(tween(Motion.SCREEN_PUSH_MS, easing = FastOutSlowInEasing)) {
            if (toEnd) it / SHARED_AXIS_OFFSET_DIVISOR else -it / SHARED_AXIS_OFFSET_DIVISOR
        } + fadeOut(tween(Motion.SCREEN_PUSH_MS))
    } else {
        fadeOut(tween(NAV_DEFAULT_FADE_MS))
    }

/** navigation-compose's own default fade, kept for every route except Now Playing. */
private const val NAV_DEFAULT_FADE_MS = 700
/** Reduce-motion replacement for the Now Playing slide. */
private const val NOW_PLAYING_FADE_MS = 100

/** The mini player sliding in after a screen arrives, and out when Now Playing or Queue opens. */
private const val MINI_PLAYER_ENTER_MS = 260
private const val MINI_PLAYER_EXIT_MS = 180

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val permission = libraryAudioPermission()
        val requestTracker = SharedPrefsPermissionRequestTracker(applicationContext)
        val app = application as SonataApplication
        // One small DataStore read before the first frame, so a Dark or System user never sees a light flash. The
        // Application already warms DataStore's file; this blocks the main thread for a few ms at most.
        val initialThemeMode = runBlocking { app.preferencesRepository.themeMode.first() }

        setContent {
            CompositionLocalProvider(LocalOnlineArtTiles provides app.onlineArtTiles) {
            // The Theme setting (i125-b): the stored value is read before setContent (no first-frame flash), then
            // the live theme follows changes at once.
            val themeMode by app.preferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = initialThemeMode)
            val darkTheme = resolveDarkTheme(themeMode, systemDark = isSystemInDarkTheme())
            // Re-applied whenever the theme changes, so the status and navigation icons stay readable (dark icons
            // on light, light icons on dark). No activity recreate.
            DisposableEffect(darkTheme) {
                applySystemBarStyle(darkTheme)
                onDispose {}
            }
            SonataTheme(darkTheme = darkTheme) {
                val viewModel: LibraryPermissionViewModel = viewModel(
                    factory = LibraryPermissionViewModel.Factory(
                        requestTracker = requestTracker,
                        // Computed once, at first composition, from `this` Activity —
                        // seeds the ViewModel so there's no flash of the wrong state.
                        initialGranted = isPermissionGranted(permission),
                        initialShouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this,
                            permission,
                        ),
                    ),
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    app.onMediaPermissionChecked(granted)
                    viewModel.onPermissionChecked(
                        granted = granted,
                        shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                            this,
                            permission,
                        ),
                    )
                }

                // Re-check on resume: covers returning from the system Settings
                // screen after a permanently-denied user flips the toggle there.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            app.onMediaPermissionChecked(isPermissionGranted(permission))
                            viewModel.onPermissionChecked(
                                granted = isPermissionGranted(permission),
                                shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                                    this@MainActivity,
                                    permission,
                                ),
                            )
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Stopped-unexpectedly dialog (i97-b). The report is read once per process start, on the IO dispatcher.
                // loadOnce keeps a rotation (a new composition) from reading again: the store was already emptied,
                // and that would wipe the report the ViewModel is still holding.
                val crashReportViewModel: CrashReportViewModel = viewModel(
                    factory = CrashReportViewModel.Factory(app.crashReportStore),
                )
                val crashReport by crashReportViewModel.report.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { crashReportViewModel.loadOnce() }

                Surface(modifier = Modifier.fillMaxSize()) {
                    when (val state = uiState) {
                        LibraryPermissionUiState.Granted -> {
                            val libraryViewModel: LibraryViewModel = viewModel(
                                factory = LibraryViewModel.Factory(
                                    app.mediaLibraryRepository,
                                    app.favoriteRepository,
                                    app.ratingRepository,
                                    app.playbackController,
                                    app.preferencesRepository,
                                    app.libraryRescanCoordinator,
                                ),
                            )
                            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
                            // Albums and Artists tabs: separate view model, so their MediaStore-derived
                            // flows only run while one of those tabs is open.
                            val collectionsViewModel: LibraryCollectionsViewModel = viewModel(
                                factory = LibraryCollectionsViewModel.Factory(app.mediaLibraryRepository),
                            )

                            // One NowPlayingViewModel instance, shared by the mini-player
                            // and the full Now Playing screen (both are just different
                            // views onto the same PlaybackController.state) — not a
                            // separate ViewModel per screen.
                            val nowPlayingViewModel: NowPlayingViewModel = viewModel(
                                factory = NowPlayingViewModel.Factory(
                                    app.playbackController,
                                    app.favoriteRepository,
                                    app.mediaLibraryRepository,
                                ),
                            )
                            val playbackState by nowPlayingViewModel.uiState.collectAsStateWithLifecycle()

                            val navController = rememberNavController()
                            val currentRoute = navController.currentBackStackEntryAsState()
                                .value?.destination?.route

                            val context = LocalContext.current
                            val resources = LocalResources.current

                            // One-shot cold-start restore: waits for the controller to
                            // actually be connected (playQueue/etc. no-op before then) and
                            // the library's first real MediaStore query to land (so
                            // restoreLastPlayedState isn't handed an artificially-empty
                            // track list and wrongly concludes every saved track was
                            // deleted) — then never runs again for this process, guarded
                            // by hasRestoredPlayback, so a later ContentObserver-driven
                            // re-emission of libraryState doesn't re-trigger it.
                            var hasRestoredPlayback by remember { mutableStateOf(false) }
                            val isLibraryLoaded = libraryState is LibraryUiState.Loaded
                            // Keyed on the derived booleans, not playbackState/libraryState
                            // themselves — those keep changing for the rest of the process's
                            // life (position ticks, sort/filter changes, ContentObserver
                            // re-queries), which would otherwise relaunch this effect on every
                            // one of those instead of just the one transition it cares about.
                            LaunchedEffect(playbackState.playback.isConnected, isLibraryLoaded) {
                                val loaded = libraryState as? LibraryUiState.Loaded
                                if (!hasRestoredPlayback && playbackState.playback.isConnected && loaded != null) {
                                    app.playbackController.restoreLastPlayedState(
                                        availableTracks = loaded.tracks,
                                        // loaded.tracks may be filtered (favorites only); smart shuffle needs the whole library.
                                        libraryTracks = app.mediaLibraryRepository.tracks().first(),
                                    )
                                    hasRestoredPlayback = true
                                }
                            }

                            // Safety-net write on backgrounding, alongside the
                            // event-driven persistence PlaybackController already does on
                            // play/pause/skip/seek/queue-mutation — covers the case where
                            // the process is killed while backgrounded with no such event
                            // having fired since the last one.
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_STOP) {
                                        app.playbackController.persistStateNow()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            // Which track's "add to playlist" sheet is open, if any. Lives
                            // here (not in a nav destination) since the sheet needs to stay
                            // reachable regardless of which screen is underneath it.
                            var addToPlaylistTrackId by remember { mutableStateOf<Long?>(null) }
                            // The track whose overflow sheet, and then whose info sheet, is open. Same reason as
                            // above: these sheets open from Library and Search rows alike.
                            var overflowTrack by remember { mutableStateOf<Track?>(null) }
                            var infoTrack by remember { mutableStateOf<Track?>(null) }
                            val moreScope = rememberCoroutineScope()
                            val snackbarHostState = remember { SnackbarHostState() }
                            // Manual rescan feedback (i14): "scanning…" while the scan runs, then the result once.
                            // The scanning message is tied to isRescanning, so it goes away when the scan ends; the
                            // result collector clears whatever is still showing before it posts its own message.
                            // Read from the shared coordinator, not libraryState: a scan started from Settings must show
                            // the same feedback, and the Library's state is not collected while Settings is on top.
                            val isRescanning by app.libraryRescanCoordinator.isRescanning.collectAsStateWithLifecycle()
                            LaunchedEffect(isRescanning) {
                                if (isRescanning) {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = resources.getString(R.string.library_rescan_scanning),
                                        duration = SnackbarDuration.Indefinite,
                                    )
                                }
                            }
                            LaunchedEffect(app.libraryRescanCoordinator) {
                                app.libraryRescanCoordinator.results.collect { result ->
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        resources.getString(
                                            if (result.timedOut) R.string.library_rescan_timed_out else R.string.library_rescan_updated,
                                        ),
                                    )
                                }
                            }
                            // M3U import and export (i55-b). The view model owns the dialogs, the conflict state and the
                            // messages; this block only hosts the system pickers and moves the bytes through.
                            val m3uViewModel: M3uViewModel = viewModel(
                                factory = M3uViewModelFactory(app.m3uImporter, app.m3uExporter, app.playlistRepository),
                            )
                            // The import picker's Uri is turned into a file name and bytes off the main thread, then handed to
                            // the view model, which previews it. Nothing is written before the user taps "import".
                            val importScope = rememberCoroutineScope()
                            val importPicker = rememberLauncherForActivityResult(
                                ActivityResultContracts.OpenDocument(),
                            ) { uri ->
                                if (uri != null) {
                                    importScope.launch {
                                        val fileName = withContext(Dispatchers.IO) {
                                            displayNameOf(context.contentResolver, uri)
                                        }
                                        m3uViewModel.onImportFilePicked(fileName) {
                                            readAllBytes(context.contentResolver, uri)
                                        }
                                    }
                                }
                            }
                            // Save as: the view model builds the bytes and passes a writer, which runs on its IO dispatcher.
                            // A cancelled picker (null Uri) leaves the remembered playlist alone; nothing is written.
                            val exportPicker = rememberLauncherForActivityResult(
                                ActivityResultContracts.CreateDocument(M3U_EXPORT_MIME_TYPE),
                            ) { uri ->
                                if (uri != null) {
                                    m3uViewModel.onExportDestinationPicked { bytes ->
                                        writeAllBytes(context.contentResolver, uri, bytes)
                                    }
                                }
                            }
                            LaunchedEffect(m3uViewModel) {
                                m3uViewModel.exportRequests.collect { suggestedName -> exportPicker.launch(suggestedName) }
                            }
                            LaunchedEffect(m3uViewModel) {
                                m3uViewModel.messages.collect { message ->
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(message.text(resources))
                                }
                            }
                            // Tapping a song to play it opens Now Playing (same call as the mini player tap).
                            // Back returns to wherever the tap came from.
                            val openNowPlaying: () -> Unit = {
                                navController.navigate(ROUTE_NOW_PLAYING) { launchSingleTop = true }
                            }
                            // Tap counts for the Library's "most played" strip.
                            val mostPlayed by remember(app) { app.playCountRepository.mostPlayed() }
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            // "On this day" (i57): real listen history only; empty until a year of history exists.
                            val onThisDay by remember(app) { app.onThisDayRepository.onThisDay() }
                                .collectAsStateWithLifecycle(initialValue = emptyList())

                            // No topBar: every screen draws its own Concept C header (RouteHeader)
                            // through its `header` slot. With no topBar the Scaffold's innerPadding
                            // carries the status-bar inset, so the headers sit below it exactly once.
                            Scaffold(
                                snackbarHost = { SonataSnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
                                bottomBar = {
                                    // The bar follows the NavHost's transition, not the instantaneous route: `currentRoute`
                                    // flips the moment back is pressed, while the outgoing Now Playing screen is still
                                    // animating out (and predictive back keeps it alive until the gesture commits). The
                                    // visible entries hold both screens until the transition is over, so the bar stays
                                    // hidden while either one is a no-bar route, then slides up once only the
                                    // destination is left. shouldShowMiniPlayer's rules are unchanged.
                                    val hasTrack = playbackState.playback.currentTrack != null
                                    val visibleEntries by navController.visibleEntries.collectAsStateWithLifecycle()
                                    val showBar = shouldShowMiniPlayer(currentRoute, hasTrack) &&
                                        visibleEntries.all { shouldShowMiniPlayer(it.destination.route, hasTrack) }
                                    val animateBar = rememberAnimationsEnabled()
                                    AnimatedVisibility(
                                        visible = showBar,
                                        enter = if (animateBar) {
                                            slideInVertically(tween(MINI_PLAYER_ENTER_MS, easing = FastOutSlowInEasing)) { it } +
                                                fadeIn(tween(MINI_PLAYER_ENTER_MS))
                                        } else {
                                            EnterTransition.None
                                        },
                                        exit = if (animateBar) {
                                            slideOutVertically(tween(MINI_PLAYER_EXIT_MS, easing = FastOutSlowInEasing)) { it } +
                                                fadeOut(tween(MINI_PLAYER_EXIT_MS))
                                        } else {
                                            ExitTransition.None
                                        },
                                    ) {
                                        MiniPlayer(
                                            state = playbackState.playback,
                                            onPlayPauseClick = nowPlayingViewModel::onPlayPauseClick,
                                            onSkipNextClick = nowPlayingViewModel::onSkipNextClick,
                                            onSkipPreviousClick = nowPlayingViewModel::onSkipPreviousClick,
                                            onClick = {
                                                navController.navigate(ROUTE_NOW_PLAYING) {
                                                    launchSingleTop = true
                                                }
                                            },
                                        )
                                    }
                                },
                            ) { innerPadding ->
                                val layoutDirection = LocalLayoutDirection.current
                                val scaffoldBottom = innerPadding.calculateBottomPadding()
                                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                                val animateNav = rememberAnimationsEnabled()
                                // The top inset is applied inside each screen (see `screen`), not around the NavHost,
                                // so a header's title that sits near the top edge stays inside the faded layer (i108).
                                CompositionLocalProvider(LocalScreenTopPadding provides innerPadding.calculateTopPadding()) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_LIBRARY,
                                    modifier = Modifier.padding(
                                        start = innerPadding.calculateStartPadding(layoutDirection),
                                        end = innerPadding.calculateEndPadding(layoutDirection),
                                    ),
                                    enterTransition = {
                                        if (targetState.destination.route != ROUTE_NOW_PLAYING) {
                                            sharedAxisEnter(fromEnd = true, animate = animateNav)
                                        } else if (animateNav) {
                                            slideInVertically(tween(Motion.CONTAINER_TRANSFORM_MS, easing = FastOutSlowInEasing)) { it }
                                        } else {
                                            fadeIn(tween(NOW_PLAYING_FADE_MS))
                                        }
                                    },
                                    // The screen under Now Playing holds still instead of sliding through it.
                                    exitTransition = {
                                        if (targetState.destination.route == ROUTE_NOW_PLAYING) {
                                            ExitTransition.None
                                        } else {
                                            sharedAxisExit(toEnd = false, animate = animateNav)
                                        }
                                    },
                                    popEnterTransition = {
                                        if (initialState.destination.route == ROUTE_NOW_PLAYING) {
                                            EnterTransition.None
                                        } else {
                                            sharedAxisEnter(fromEnd = false, animate = animateNav)
                                        }
                                    },
                                    popExitTransition = {
                                        if (initialState.destination.route != ROUTE_NOW_PLAYING) {
                                            sharedAxisExit(toEnd = true, animate = animateNav)
                                        } else if (animateNav) {
                                            slideOutVertically(tween(Motion.CONTAINER_TRANSFORM_MS, easing = FastOutSlowInEasing)) { it }
                                        } else {
                                            fadeOut(tween(NOW_PLAYING_FADE_MS))
                                        }
                                    },
                                ) {
                                    screen(ROUTE_LIBRARY, scaffoldBottom, navBarBottom) {
                                        LibraryScreen(
                                            state = libraryState,
                                            albumsState = collectionsViewModel.albumsState,
                                            artistsState = collectionsViewModel.artistsState,
                                            genresState = collectionsViewModel.genresState,
                                            foldersState = collectionsViewModel.foldersState,
                                            onTrackClick = { index ->
                                                // playQueue hands the whole tapped list to
                                                // the controller as the new queue, starting
                                                // at the tapped index — the controller, not
                                                // this screen, owns "what plays next" per
                                                // docs/ARCHITECTURE.md.
                                                val loaded = libraryState as? LibraryUiState.Loaded
                                                loaded?.let {
                                                    app.playbackController.playQueue(it.tracks, index, countAsUserPick = true)
                                                    openNowPlaying()
                                                }
                                            },
                                            mostPlayed = mostPlayed,
                                            onMostPlayedClick = { index ->
                                                // The strip's own tracks are the queue, like every tapped list.
                                                app.playbackController.playQueue(mostPlayed, index, countAsUserPick = true)
                                                openNowPlaying()
                                            },
                                            onThisDay = onThisDay,
                                            onOnThisDayClick = { index ->
                                                // Same as the most-played strip: the strip's own tracks are the queue.
                                                app.playbackController.playQueue(onThisDay, index, countAsUserPick = true)
                                                openNowPlaying()
                                            },
                                            onTrackOverflowClick = { index ->
                                                val loaded = libraryState as? LibraryUiState.Loaded
                                                overflowTrack = loaded?.tracks?.getOrNull(index)
                                            },
                                            onFavoritesOnlyChange = libraryViewModel::onFavoritesOnlyChange,
                                            onSortFilterApply = { order, direction, favoritesOnly, minRating ->
                                                libraryViewModel.onApplySortFilter(
                                                    SortFilterDraft(order, direction, favoritesOnly, minRating),
                                                )
                                            },
                                            onAlbumClick = { album -> navController.navigate(albumDetailRoute(album.id)) { launchSingleTop = true } },
                                            onArtistClick = { artist -> navController.navigate(artistDetailRoute(artist.id)) { launchSingleTop = true } },
                                            onGenreClick = { genre -> navController.navigate(genreDetailRoute(genre.id)) { launchSingleTop = true } },
                                            onFolderClick = { folder -> navController.navigate(folderDetailRoute(folder.id)) { launchSingleTop = true } },
                                            onRescan = libraryViewModel::rescan,
                                            header = { NavControllerHeader(ROUTE_LIBRARY, navController) },
                                        )
                                    }
                                    screen(ROUTE_NOW_PLAYING, scaffoldBottom, navBarBottom) {
                                        NowPlayingScreen(
                                            state = playbackState,
                                            onPlayPauseClick = nowPlayingViewModel::onPlayPauseClick,
                                            onSkipNextClick = nowPlayingViewModel::onSkipNextClick,
                                            onSkipPreviousClick = nowPlayingViewModel::onSkipPreviousClick,
                                            onSeek = nowPlayingViewModel::onSeek,
                                            onShuffleClick = nowPlayingViewModel::onShuffleClick,
                                            onRepeatClick = nowPlayingViewModel::onRepeatClick,
                                            onToggleFavoriteClick = nowPlayingViewModel::onToggleFavoriteClick,
                                            header = { NavControllerHeader(ROUTE_NOW_PLAYING, navController) },
                                            // Swipe down = the "< back" link.
                                            onDismiss = { navController.popBackStack() },
                                            // Interim: 3c-6 replaces this with the queue / save / more row.
                                            onQueueClick = {
                                                navController.navigate(ROUTE_QUEUE) { launchSingleTop = true }
                                            },
                                            // The same overflow sheet as a Library / Search row, for the playing
                                            // track. The sheet needs the full Track (album and artist ids), which the
                                            // queue item lacks, so look it up in the whole library (not the filtered
                                            // Library list).
                                            onMoreClick = {
                                                val currentId = playbackState.playback.currentTrack?.trackId
                                                if (currentId != null) {
                                                    moreScope.launch {
                                                        val found = app.mediaLibraryRepository.allTracks().first()
                                                            .firstOrNull { it.id == currentId }
                                                        if (found != null) {
                                                            overflowTrack = found
                                                        } else {
                                                            // Gone from the library (file deleted since it was queued).
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            snackbarHostState.showSnackbar(
                                                                resources.getString(R.string.now_playing_more_missing),
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    screen(ROUTE_SETTINGS, scaffoldBottom, navBarBottom) {
                                        // Checked once per Settings entry; decides whether the Audio section exists (i16).
                                        val equalizerAvailable = rememberSystemEqualizerAvailable()
                                        val settingsViewModel: SettingsViewModel = viewModel(
                                            factory = SettingsViewModel.Factory(
                                                app.mediaLibraryRepository,
                                                PackageVersionProvider(app),
                                                app.listenRepository,
                                                app.preferencesRepository,
                                                equalizerAvailable,
                                                AndroidDeviceInfoProvider(PackageVersionProvider(app)),
                                                app.onlineArtRepository,
                                            ),
                                        )
                                        val settingsScope = rememberCoroutineScope()
                                        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                                        // Backup and restore (i99). Save as / open go through the system pickers; the
                                        // bytes move on the view model's IO dispatcher. A cancelled picker writes nothing.
                                        val backupViewModel: BackupViewModel = viewModel(
                                            factory = BackupViewModelFactory(app.backupActions),
                                        )
                                        val createBackupPicker = rememberLauncherForActivityResult(
                                            ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
                                        ) { uri ->
                                            if (uri != null) {
                                                backupViewModel.onBackupDestinationPicked { bytes ->
                                                    writeAllBytes(context.contentResolver, uri, bytes)
                                                }
                                            }
                                        }
                                        val restoreBackupPicker = rememberLauncherForActivityResult(
                                            ActivityResultContracts.OpenDocument(),
                                        ) { uri ->
                                            if (uri != null) {
                                                backupViewModel.onRestoreFilePicked { readAllBytes(context.contentResolver, uri) }
                                            }
                                        }
                                        LaunchedEffect(backupViewModel) {
                                            backupViewModel.createRequests.collect { suggestedName -> createBackupPicker.launch(suggestedName) }
                                        }
                                        LaunchedEffect(backupViewModel) {
                                            backupViewModel.messages.collect { message ->
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(message.text(resources))
                                            }
                                        }
                                        // "Clear online data" (i116-b): the snackbar comes once the clear has finished.
                                        LaunchedEffect(settingsViewModel) {
                                            settingsViewModel.onlineDataCleared.collect {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    resources.getString(R.string.settings_online_data_cleared),
                                                )
                                            }
                                        }
                                        val rescanInProgress by app.libraryRescanCoordinator.isRescanning
                                            .collectAsStateWithLifecycle()
                                        SettingsScreen(
                                            state = settingsState,
                                            isRescanning = rescanInProgress,
                                            onRescan = app.libraryRescanCoordinator::rescan,
                                            onLicensesClick = { navController.navigate(ROUTE_LICENSES) { launchSingleTop = true } },
                                            onMinDurationSelected = settingsViewModel::onMinDurationSelected,
                                            onVolumeNormalizationSelected = settingsViewModel::onVolumeNormalizationSelected,
                                            onThemeModeSelected = settingsViewModel::onThemeModeSelected,
                                            onHeadsetAutoPlayToggled = settingsViewModel::onHeadsetAutoPlayToggled,
                                            onSmartShuffleSimilarityChosen = settingsViewModel::onSmartShuffleSimilarityChosen,
                                            onCopyDeviceInfo = {
                                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                                clipboard.setPrimaryClip(
                                                    ClipData.newPlainText(
                                                        resources.getString(R.string.settings_device_info_clip_label),
                                                        settingsViewModel.deviceInfoReport(),
                                                    ),
                                                )
                                                settingsScope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    snackbarHostState.showSnackbar(
                                                        resources.getString(R.string.settings_device_info_copied),
                                                    )
                                                }
                                            },
                                            onExcludedFoldersClick = {
                                                navController.navigate(ROUTE_EXCLUDED_FOLDERS) { launchSingleTop = true }
                                            },
                                            onListeningHistoryClick = {
                                                navController.navigate(ROUTE_STATS) { launchSingleTop = true }
                                            },
                                            onCreateBackupClick = backupViewModel::onCreateBackupClicked,
                                            onRestoreBackupClick = { restoreBackupPicker.launch(BACKUP_RESTORE_MIME_TYPES) },
                                            onOnlineSourcesToggled = settingsViewModel::onOnlineSourcesToggled,
                                            onOnlineExplainerConfirmed = settingsViewModel::onOnlineExplainerConfirmed,
                                            onOnlineExplainerDismissed = settingsViewModel::onOnlineExplainerDismissed,
                                            onOnlineWifiOnlyToggled = settingsViewModel::onOnlineWifiOnlyToggled,
                                            onClearOnlineDataConfirmed = settingsViewModel::onClearOnlineDataConfirmed,
                                            header = { NavControllerHeader(ROUTE_SETTINGS, navController) },
                                        )
                                        BackupDialogHost(backupViewModel)
                                    }
                                    screen(ROUTE_EXCLUDED_FOLDERS, scaffoldBottom, navBarBottom) {
                                        // One view model per visit to the screen, scoped to its back-stack entry.
                                        val excludedFoldersViewModel: ExcludedFoldersViewModel = viewModel(
                                            factory = ExcludedFoldersViewModel.Factory(
                                                app.mediaLibraryRepository,
                                                app.preferencesRepository,
                                            ),
                                        )
                                        val excludedFoldersState by excludedFoldersViewModel.uiState.collectAsStateWithLifecycle()
                                        ExcludedFoldersScreen(
                                            state = excludedFoldersState,
                                            onFolderExcludedChange = excludedFoldersViewModel::onFolderExcludedChange,
                                            header = { NavControllerHeader(ROUTE_EXCLUDED_FOLDERS, navController) },
                                        )
                                    }
                                    screen(ROUTE_STATS, scaffoldBottom, navBarBottom) {
                                        // One view model per visit, scoped to its back-stack entry (the range resets on a new visit).
                                        val statsViewModel: StatsViewModel = viewModel(
                                            factory = StatsViewModel.Factory(app.statsRepository),
                                        )
                                        val statsState by statsViewModel.uiState.collectAsStateWithLifecycle()
                                        // Captured once per visit, so the masthead's dates do not change under the reader.
                                        val today = remember { LocalDate.now(ZoneId.systemDefault()) }
                                        StatsScreen(
                                            state = statsState,
                                            today = today,
                                            onRangeSelected = statsViewModel::onRangeSelected,
                                            header = { NavControllerHeader(ROUTE_STATS, navController) },
                                        )
                                    }
                                    screen(ROUTE_LICENSES, scaffoldBottom, navBarBottom) {
                                        LicensesScreen(
                                            entries = OpenSourceLicenses.entries,
                                            onEntryClick = { entry ->
                                                navController.navigate(licenseTextRoute(entry.licenseKey)) { launchSingleTop = true }
                                            },
                                            header = { NavControllerHeader(ROUTE_LICENSES, navController) },
                                        )
                                    }
                                    screen(
                                        route = ROUTE_LICENSE_TEXT_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("licenseKey") { type = NavType.StringType }),
                                    ) { backStackEntry ->
                                        val licenseKey = backStackEntry.arguments?.getString("licenseKey").orEmpty()
                                        val entry = OpenSourceLicenses.entries.firstOrNull { it.licenseKey == licenseKey }
                                        // The application's resources, not this Activity's: the ViewModel outlives a rotation.
                                        val appResources = app.resources
                                        // Keyed by the license, so each sub-screen gets its own ViewModel and text.
                                        val licenseTextViewModel: LicenseTextViewModel = viewModel(
                                            key = licenseKey,
                                            factory = LicenseTextViewModel.Factory(
                                                licenseKey = licenseKey,
                                                readRaw = { id -> appResources.openRawResource(id).bufferedReader().use { it.readText() } },
                                            ),
                                        )
                                        val licenseTextState by licenseTextViewModel.uiState.collectAsStateWithLifecycle()
                                        LicenseTextScreen(
                                            licenseName = entry?.licenseName.orEmpty(),
                                            state = licenseTextState,
                                            header = { NavControllerHeader(ROUTE_LICENSE_TEXT_PATTERN, navController) },
                                        )
                                    }
                                    screen(ROUTE_QUEUE, scaffoldBottom, navBarBottom) {
                                        val queueViewModel: QueueViewModel = viewModel(
                                            factory = QueueViewModel.Factory(app.playbackController, app.mediaLibraryRepository),
                                        )
                                        val queueState by queueViewModel.uiState.collectAsStateWithLifecycle()
                                        QueueScreen(
                                            state = queueState,
                                            onQueueItemClick = queueViewModel::onQueueItemClick,
                                            onReorder = queueViewModel::onReorder,
                                            onRemove = queueViewModel::onRemove,
                                            onClear = queueViewModel::onClear,
                                            onHistoryItemClick = queueViewModel::onHistoryItemClick,
                                            header = { NavControllerHeader(ROUTE_QUEUE, navController) },
                                        )
                                    }
                                    screen(ROUTE_SEARCH, scaffoldBottom, navBarBottom) {
                                        val searchViewModel: SearchViewModel = viewModel(
                                            factory = SearchViewModel.Factory(
                                                app.mediaLibraryRepository,
                                                app.favoriteRepository,
                                                app.playbackController,
                                            ),
                                        )
                                        val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
                                        SearchScreen(
                                            state = searchState,
                                            onTrackClick = { index ->
                                                // Same "hand the whole tapped list to the
                                                // controller as the new queue" pattern as the
                                                // library screen — search results are their
                                                // own queue source, not a filtered view of
                                                // the library's.
                                                val loaded = searchState as? SearchUiState.Loaded
                                                loaded?.let {
                                                    app.playbackController.playQueue(it.results, index, countAsUserPick = true)
                                                    openNowPlaying()
                                                }
                                            },
                                            onTrackOverflowClick = { index ->
                                                val loaded = searchState as? SearchUiState.Loaded
                                                overflowTrack = loaded?.results?.getOrNull(index)
                                            },
                                            onArtistClick = { artist -> navController.navigate(artistDetailRoute(artist.id)) { launchSingleTop = true } },
                                            onAlbumClick = { album -> navController.navigate(albumDetailRoute(album.id)) { launchSingleTop = true } },
                                            header = {
                                                // queryText is synchronous snapshot state, so the field
                                                // never lags its own edits (docs/CONVENTIONS.md).
                                                NavControllerHeader(
                                                    route = ROUTE_SEARCH,
                                                    navController = navController,
                                                    searchQuery = searchViewModel.queryText,
                                                    onSearchQueryChange = searchViewModel::onQueryChange,
                                                )
                                            },
                                        )
                                    }
                                    screen(ROUTE_PLAYLISTS, scaffoldBottom, navBarBottom) {
                                        val playlistsViewModel: PlaylistsViewModel = viewModel(
                                            factory = PlaylistsViewModel.Factory(app.playlistRepository, app.playbackController),
                                        )
                                        val playlistsState by playlistsViewModel.uiState.collectAsStateWithLifecycle()
                                        PlaylistsScreen(
                                            state = playlistsState,
                                            autoCounts = autoCollectionCounts(app),
                                            onAutoCollectionClick = { kind ->
                                                navController.navigate(autoCollectionRoute(kind)) { launchSingleTop = true }
                                            },
                                            onPlaylistClick = { playlistId ->
                                                navController.navigate(playlistDetailRoute(playlistId))
                                            },
                                            onImportClick = { importPicker.launch(M3U_IMPORT_MIME_TYPES) },
                                            onExportClick = m3uViewModel::onExportClick,
                                            importDialogs = { M3uImportDialogHost(m3uViewModel) },
                                            onCreateConfirm = playlistsViewModel::onCreatePlaylist,
                                            onRenameConfirm = playlistsViewModel::onRenamePlaylist,
                                            onDeleteConfirm = playlistsViewModel::onDeletePlaylist,
                                            onPinClick = playlistsViewModel::onPinClick,
                                            onUnpinClick = playlistsViewModel::onUnpinClick,
                                            onPlayClick = playlistsViewModel::onPlay,
                                            onShuffleClick = playlistsViewModel::onShuffle,
                                            playlistTracks = playlistsViewModel::playlistTracks,
                                            header = { NavControllerHeader(ROUTE_PLAYLISTS, navController) },
                                        )
                                    }
                                    screen(
                                        route = ROUTE_PLAYLIST_DETAIL_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val playlistId = backStackEntry.arguments?.getLong("playlistId")
                                        if (playlistId != null) {
                                            val playlistDetailViewModel: PlaylistDetailViewModel = viewModel(
                                                key = "playlistDetail_$playlistId",
                                                factory = PlaylistDetailViewModel.Factory(
                                                    playlistId,
                                                    app.playlistRepository,
                                                    app.playbackController,
                                                ),
                                            )
                                            val detailState by playlistDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            PlaylistDetailScreen(
                                                state = detailState,
                                                onReorder = playlistDetailViewModel::onReorder,
                                                onPlayAll = playlistDetailViewModel::onPlayAll,
                                                onShuffle = playlistDetailViewModel::onShuffle,
                                                onTrackClick = { index ->
                                                    playlistDetailViewModel.onTrackClick(index)
                                                    openNowPlaying()
                                                },
                                                onRemove = playlistDetailViewModel::onRemove,
                                                onUnpin = playlistDetailViewModel::onUnpin,
                                                // Back to the Playlists list (not a bare pop): if the
                                                // user already backed out, this is a no-op instead of
                                                // popping the screen underneath it.
                                                onNotFound = {
                                                    navController.popBackStack(
                                                        ROUTE_PLAYLISTS,
                                                        inclusive = false,
                                                    )
                                                },
                                                // Same pop as the Lists -> Library tab, so the back stack never grows.
                                                onBrowseLibrary = {
                                                    navController.performNavTabAction(NavTabAction.PopToLibrary)
                                                },
                                                header = {
                                                    NavControllerHeader(playlistDetailRoute(playlistId), navController)
                                                },
                                            )
                                        } else {
                                            // Shouldn't happen — playlistDetailRoute() is the
                                            // only place that builds this route, and it always
                                            // supplies a Long. Bail to the library rather than
                                            // leaving a permanently blank screen if it ever does.
                                            LaunchedEffect(Unit) {
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                    screen(
                                        route = ROUTE_ALBUM_DETAIL_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val albumId = backStackEntry.arguments?.getLong("albumId")
                                        if (albumId != null) {
                                            val albumDetailViewModel: AlbumDetailViewModel = viewModel(
                                                key = "albumDetail_$albumId",
                                                factory = AlbumDetailViewModel.Factory(
                                                    albumId,
                                                    app.mediaLibraryRepository,
                                                    app.favoriteRepository,
                                                    app.playbackController,
                                                    app.onlineCovers,
                                                ),
                                            )
                                            val albumDetailState by albumDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            AlbumDetailScreen(
                                                state = albumDetailState,
                                                onPlayAll = albumDetailViewModel::onPlayAll,
                                                onShuffle = albumDetailViewModel::onShuffle,
                                                onTrackClick = { index ->
                                                    albumDetailViewModel.onTrackClick(index)
                                                    openNowPlaying()
                                                },
                                                // The album's files are gone: leave this screen (named pop, like the
                                                // playlist detail: a bare pop would pop the screen underneath if the
                                                // user had already backed out).
                                                onNotFound = {
                                                    navController.popBackStack(ROUTE_ALBUM_DETAIL_PATTERN, inclusive = true)
                                                },
                                                header = {
                                                    NavControllerHeader(albumDetailRoute(albumId), navController)
                                                },
                                                onChangeCover = albumDetailViewModel::onChangeCoverOpened,
                                                onRemoveCover = albumDetailViewModel::onRemoveCover,
                                                onCoverPicked = albumDetailViewModel::onCoverPicked,
                                                onCoverPickerDismissed = albumDetailViewModel::onCoverPickerDismissed,
                                            )
                                        } else {
                                            // Only albumDetailRoute() builds this route and it always supplies a Long.
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }
                                    screen(
                                        route = ROUTE_ARTIST_DETAIL_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("artistId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val artistId = backStackEntry.arguments?.getLong("artistId")
                                        if (artistId != null) {
                                            val artistDetailViewModel: ArtistDetailViewModel = viewModel(
                                                key = "artistDetail_$artistId",
                                                factory = ArtistDetailViewModel.Factory(
                                                    artistId,
                                                    app.mediaLibraryRepository,
                                                    app.favoriteRepository,
                                                    app.playbackController,
                                                ),
                                            )
                                            val artistDetailState by artistDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            ArtistDetailScreen(
                                                state = artistDetailState,
                                                onPlayAll = artistDetailViewModel::onPlayAll,
                                                onShuffle = artistDetailViewModel::onShuffle,
                                                onTrackClick = { index ->
                                                    artistDetailViewModel.onTrackClick(index)
                                                    openNowPlaying()
                                                },
                                                // The strip pushes that album's own detail (a nested push).
                                                onAlbumClick = { album ->
                                                    navController.navigate(albumDetailRoute(album.id)) { launchSingleTop = true }
                                                },
                                                onNotFound = {
                                                    navController.popBackStack(ROUTE_ARTIST_DETAIL_PATTERN, inclusive = true)
                                                },
                                                header = {
                                                    NavControllerHeader(artistDetailRoute(artistId), navController)
                                                },
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }
                                    // Genre detail (i54-a): reached from the Library's Genres tab. Its tracks open the same
                                    // overflow sheet as a Library row (hosted here, like the other track sheets).
                                    screen(
                                        route = ROUTE_GENRE_DETAIL_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("genreId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val genreId = backStackEntry.arguments?.getLong("genreId")
                                        if (genreId != null) {
                                            val genreDetailViewModel: GenreDetailViewModel = viewModel(
                                                key = "genreDetail_$genreId",
                                                factory = GenreDetailViewModel.Factory(
                                                    genreId,
                                                    app.mediaLibraryRepository,
                                                    app.favoriteRepository,
                                                    app.playbackController,
                                                ),
                                            )
                                            val genreDetailState by genreDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            GenreDetailScreen(
                                                state = genreDetailState,
                                                onPlayAll = genreDetailViewModel::onPlayAll,
                                                onShuffle = genreDetailViewModel::onShuffle,
                                                onTrackClick = { index ->
                                                    genreDetailViewModel.onTrackClick(index)
                                                    openNowPlaying()
                                                },
                                                onTrackOverflowClick = { index ->
                                                    overflowTrack = (genreDetailState as? GenreDetailUiState.Loaded)?.tracks?.getOrNull(index)
                                                },
                                                onNotFound = {
                                                    navController.popBackStack(ROUTE_GENRE_DETAIL_PATTERN, inclusive = true)
                                                },
                                                header = {
                                                    NavControllerHeader(genreDetailRoute(genreId), navController)
                                                },
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }
                                    // Folder detail (i54-b): reached from the Library's Folders tab. Same shape as genre
                                    // detail: its rows open the track overflow sheet hosted here.
                                    screen(
                                        route = ROUTE_FOLDER_DETAIL_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("folderId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val folderId = backStackEntry.arguments?.getLong("folderId")
                                        if (folderId != null) {
                                            val folderDetailViewModel: FolderDetailViewModel = viewModel(
                                                key = "folderDetail_$folderId",
                                                factory = FolderDetailViewModel.Factory(
                                                    folderId,
                                                    app.mediaLibraryRepository,
                                                    app.favoriteRepository,
                                                    app.playbackController,
                                                ),
                                            )
                                            val folderDetailState by folderDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            FolderDetailScreen(
                                                state = folderDetailState,
                                                onPlayAll = folderDetailViewModel::onPlayAll,
                                                onShuffle = folderDetailViewModel::onShuffle,
                                                onTrackClick = { index ->
                                                    folderDetailViewModel.onTrackClick(index)
                                                    openNowPlaying()
                                                },
                                                onTrackOverflowClick = { index ->
                                                    overflowTrack = (folderDetailState as? FolderDetailUiState.Loaded)?.tracks?.getOrNull(index)
                                                },
                                                onNotFound = {
                                                    navController.popBackStack(ROUTE_FOLDER_DETAIL_PATTERN, inclusive = true)
                                                },
                                                header = {
                                                    NavControllerHeader(folderDetailRoute(folderId), navController)
                                                },
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }
                                    // Auto collections (i53-a): "recently added" and "most played", reached from the Lists
                                    // screen's "auto" section. One parameterized page; its rows open the track overflow sheet
                                    // hosted here. The view model takes no PlaybackController, so playback is done here.
                                    screen(
                                        route = ROUTE_AUTO_COLLECTION_PATTERN,
                                        scaffoldBottom = scaffoldBottom,
                                        navBarBottom = navBarBottom,
                                        arguments = listOf(navArgument("kind") { type = NavType.StringType }),
                                    ) { backStackEntry ->
                                        val kind = AutoCollection.fromRouteKey(backStackEntry.arguments?.getString("kind"))
                                        if (kind != null) {
                                            val autoCollectionViewModel: AutoCollectionViewModel = viewModel(
                                                key = "autoCollection_${kind.routeKey}",
                                                factory = AutoCollectionViewModel.Factory(
                                                    kind,
                                                    app.mediaLibraryRepository,
                                                    app.playCountRepository,
                                                    app.favoriteRepository,
                                                    app.listenRepository,
                                                ),
                                            )
                                            val autoCollectionState by autoCollectionViewModel.uiState.collectAsStateWithLifecycle()
                                            val tracks = (autoCollectionState as? AutoCollectionUiState.Loaded)?.tracks.orEmpty()
                                            val playback = remember(app) { DetailPlayback(app.playbackController) }
                                            AutoCollectionScreen(
                                                kind = kind,
                                                state = autoCollectionState,
                                                onPlayAll = { playback.playAll(tracks) },
                                                onShuffle = { playback.shuffle(tracks) },
                                                onTrackClick = { index ->
                                                    playback.playFrom(tracks, index)
                                                    openNowPlaying()
                                                },
                                                onTrackOverflowClick = { index -> overflowTrack = tracks.getOrNull(index) },
                                                header = {
                                                    NavControllerHeader(autoCollectionRoute(kind), navController)
                                                },
                                            )
                                        } else {
                                            // Only autoCollectionRoute() builds this route; bail out rather than leave a blank screen.
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }
                                }
                                }
                            }

                            // Track overflow sheet: hosted here (spans every screen above) because Library and
                            // Search rows both open it. Every action closes it first, so navigation and the
                            // follow-on sheets (add to playlist, track info) never open underneath it.
                            overflowTrack?.let { track ->
                                val isFavorite by remember(track.id) { app.favoriteRepository.isFavorite(track.id) }
                                    .collectAsStateWithLifecycle(initialValue = false)
                                val rating by remember(track.id) { app.ratingRepository.rating(track.id) }
                                    .collectAsStateWithLifecycle(initialValue = null)
                                TrackOverflowSheet(
                                    track = track,
                                    isFavorite = isFavorite,
                                    rating = rating,
                                    // Process scope, not the sheet's: the write must finish even if the sheet has closed.
                                    onRate = { star -> app.applicationScope.launch { app.ratingRepository.onStarTapped(track.id, star) } },
                                    onPlayNext = { app.playbackController.playNext(track) },
                                    onAddToQueue = { app.playbackController.addToQueue(track) },
                                    onAddToPlaylist = { addToPlaylistTrackId = track.id },
                                    onToggleFavorite = { libraryViewModel.onToggleFavorite(track.id) },
                                    onGoToAlbum = {
                                        navController.navigate(albumDetailRoute(track.albumId)) { launchSingleTop = true }
                                    },
                                    onGoToArtist = {
                                        navController.navigate(artistDetailRoute(primaryArtistId(track))) { launchSingleTop = true }
                                    },
                                    onTrackInfo = { infoTrack = track },
                                    onDismiss = { overflowTrack = null },
                                )
                            }

                            // Track info sheet: the file details are read on demand, off the main thread, when it opens.
                            infoTrack?.let { track ->
                                val details by produceState<TrackDetails?>(initialValue = null, track.id) {
                                    value = app.trackDetailsReader.read(track)
                                }
                                val rating by remember(track.id) { app.ratingRepository.rating(track.id) }
                                    .collectAsStateWithLifecycle(initialValue = null)
                                TrackInfoSheet(
                                    details = details,
                                    rating = rating,
                                    onRate = { star -> app.applicationScope.launch { app.ratingRepository.onStarTapped(track.id, star) } },
                                    onDismiss = { infoTrack = null },
                                )
                            }

                            // Add-to-playlist sheet — hosted here (spans every screen
                            // above), not as a NavHost destination, since it's a modal
                            // overlay a track's overflow sheet can open regardless of
                            // which screen is currently showing underneath it.
                            val trackId = addToPlaylistTrackId
                            if (trackId != null) {
                                val addToPlaylistViewModel: AddToPlaylistViewModel = viewModel(
                                    key = "addToPlaylist_$trackId",
                                    factory = AddToPlaylistViewModel.Factory(trackId, app.playlistRepository),
                                )
                                val addToPlaylistState by addToPlaylistViewModel.uiState.collectAsStateWithLifecycle()
                                // The sheet renders in its own window, layered
                                // above the Scaffold — a snackbar shown on the Scaffold's
                                // SnackbarHost would compose and time out invisibly
                                // behind the sheet. Give the sheet its own host so
                                // add/remove feedback is visible while it's still open.
                                // Scoped to this sheet's own lifetime: dismissing the
                                // sheet before a snackbar finishes cancels it along with
                                // this whole composable subtree, so a quick toggle-then-
                                // dismiss shows no confirmation at all. Accepted tradeoff
                                // for now — flag if that turns out to matter in practice.
                                val sheetSnackbarHostState = remember { SnackbarHostState() }

                                LaunchedEffect(addToPlaylistViewModel) {
                                    addToPlaylistViewModel.events.collect { event ->
                                        val message = when (event) {
                                            is AddToPlaylistEvent.Added -> resources.getString(
                                                R.string.add_to_playlist_added_toast,
                                                event.playlistName,
                                            )
                                            is AddToPlaylistEvent.Removed -> resources.getString(
                                                R.string.add_to_playlist_removed_toast,
                                                event.playlistName,
                                            )
                                        }
                                        sheetSnackbarHostState.showSnackbar(message)
                                    }
                                }

                                BottomSheetFrame(onDismiss = { addToPlaylistTrackId = null }) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        AddToPlaylistSheetContent(
                                            state = addToPlaylistState,
                                            onToggle = addToPlaylistViewModel::onToggle,
                                            onCreateAndAdd = addToPlaylistViewModel::onCreateAndAdd,
                                            onDone = { addToPlaylistTrackId = null },
                                        )
                                        SonataSnackbarHost(
                                            hostState = sheetSnackbarHostState,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                // Clear of the `done` row at the sheet's foot.
                                                .padding(bottom = 64.dp),
                                        )
                                    }
                                }
                            }
                        }
                        is LibraryPermissionUiState.NotGranted -> LibraryPermissionScreen(
                            state = state,
                            onAllowAccessClick = {
                                viewModel.onRequestLaunched()
                                launcher.launch(permission)
                            },
                            onOpenSettingsClick = { openAppSettings() },
                        )
                    }

                    // "Sonata stopped unexpectedly" (i97-b): over whichever screen is showing, the permission one included.
                    // The window is a Dialog, so its place in this tree does not matter for layering.
                    crashReport?.let { text ->
                        CrashReportDialog(
                            report = text,
                            onCopy = {
                                getSystemService(ClipboardManager::class.java).setPrimaryClip(
                                    ClipData.newPlainText(getString(R.string.crash_report_clip_label), text),
                                )
                            },
                            onClose = crashReportViewModel::onDismiss,
                        )
                    }
                }
            }
            }
        }
    }

    private fun isPermissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    /**
     * Edge-to-edge with the system bar icons matching the app theme (i125-b): dark icons on the light theme, light
     * icons on the dark theme. Calling it again is how the bars follow a theme change.
     */
    private fun applySystemBarStyle(darkTheme: Boolean) {
        val style = if (darkTheme) {
            SystemBarStyle.dark(scrim = android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT,
            )
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}

/**
 * The current track count of each auto collection (i53-a), for the Lists screen's "auto" rows. Each count is the size
 * of that collection's own page (the same [AutoCollectionViewModel] the page uses), so a row and its page cannot
 * disagree. A kind whose count has not loaded yet is absent from the map. The view models are scoped to the Lists
 * back-stack entry, and their flows only run while Lists is shown.
 */
@Composable
private fun autoCollectionCounts(app: SonataApplication): Map<AutoCollection, Int> {
    val counts = mutableMapOf<AutoCollection, Int>()
    AutoCollection.entries.forEach { kind ->
        val viewModel: AutoCollectionViewModel = viewModel(
            key = "autoCollectionCount_${kind.routeKey}",
            factory = AutoCollectionViewModel.Factory(
                kind,
                app.mediaLibraryRepository,
                app.playCountRepository,
                app.favoriteRepository,
                app.listenRepository,
            ),
        )
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        (state as? AutoCollectionUiState.Loaded)?.let { counts[kind] = it.tracks.size }
    }
    return counts
}

/**
 * A `composable` that applies its own bottom padding ([screenBottomPadding]) and, for Now Playing,
 * an opaque background so the screen below never shows through while it slides.
 */
private fun NavGraphBuilder.screen(
    route: String,
    scaffoldBottom: Dp,
    navBarBottom: Dp,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry ->
        val base = if (route == ROUTE_NOW_PLAYING) Modifier.background(MaterialTheme.colorScheme.background) else Modifier
        Box(
            base.fillMaxSize().padding(
                top = LocalScreenTopPadding.current,
                bottom = screenBottomPadding(route, scaffoldBottom, navBarBottom),
            ),
        ) {
            content(entry)
        }
    }
}

/** The picked file's display name, or its last path segment when the provider does not say (empty if neither). */
private fun displayNameOf(resolver: ContentResolver, uri: Uri): String =
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()

/** The whole picked file. Runs on the view model's IO dispatcher. */
private fun readAllBytes(resolver: ContentResolver, uri: Uri): ByteArray =
    resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("could not open the picked file")

/** Replaces the chosen file's contents with [bytes] ("wt" truncates first). Runs on the view model's IO dispatcher. */
private fun writeAllBytes(resolver: ContentResolver, uri: Uri, bytes: ByteArray) {
    val out = resolver.openOutputStream(uri, "wt") ?: throw IOException("could not open the chosen file for writing")
    out.use { it.write(bytes) }
}
