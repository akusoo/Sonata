package com.fadhli.sonata

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fadhli.sonata.ui.favorites.FavoritesScreen
import com.fadhli.sonata.ui.favorites.FavoritesUiState
import com.fadhli.sonata.ui.favorites.FavoritesViewModel
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.library.LibraryViewModel
import com.fadhli.sonata.ui.library.SortOrder
import com.fadhli.sonata.ui.nowplaying.MiniPlayer
import com.fadhli.sonata.ui.nowplaying.NowPlayingScreen
import com.fadhli.sonata.ui.nowplaying.NowPlayingViewModel
import com.fadhli.sonata.ui.permission.LibraryPermissionScreen
import com.fadhli.sonata.ui.permission.LibraryPermissionUiState
import com.fadhli.sonata.ui.permission.LibraryPermissionViewModel
import com.fadhli.sonata.ui.permission.SharedPrefsPermissionRequestTracker
import com.fadhli.sonata.ui.permission.libraryAudioPermission
import com.fadhli.sonata.ui.playlist.AddToPlaylistEvent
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

/** Navigation destinations reachable once the library permission is granted. */
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_NOW_PLAYING = "nowPlaying"
private const val ROUTE_PLAYLISTS = "playlists"
private const val ROUTE_PLAYLIST_DETAIL_PATTERN = "playlistDetail/{playlistId}"
private const val ROUTE_FAVORITES = "favorites"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_QUEUE = "queue"
private fun playlistDetailRoute(playlistId: Long) = "playlistDetail/$playlistId"

/**
 * Whether the persistent mini-player should render in the `Scaffold`'s
 * `bottomBar`. Pulled out as a pure function — real product logic (get it
 * wrong and the mini-player either overlays Now Playing or fails to appear,
 * both visible bugs) — rather than left as an inline boolean expression,
 * matching this codebase's existing precedent for this exact shape of
 * decision ([com.fadhli.sonata.ui.permission.LibraryPermissionUiState.resolve],
 * [com.fadhli.sonata.playback.shouldStopOnTaskRemoved]).
 *
 * Hidden on the Now Playing screen itself (redundant with the real thing)
 * and before anything has ever been loaded into the queue.
 */
internal fun shouldShowMiniPlayer(currentRoute: String?, hasCurrentTrack: Boolean): Boolean =
    currentRoute != ROUTE_NOW_PLAYING && hasCurrentTrack

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val permission = libraryAudioPermission()
        val requestTracker = SharedPrefsPermissionRequestTracker(applicationContext)
        val app = application as SonataApplication

        setContent {
            SonataTheme {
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

                Surface(modifier = Modifier.fillMaxSize()) {
                    when (val state = uiState) {
                        LibraryPermissionUiState.Granted -> {
                            val libraryViewModel: LibraryViewModel = viewModel(
                                factory = LibraryViewModel.Factory(
                                    app.mediaLibraryRepository,
                                    app.favoriteRepository,
                                    app.playbackController,
                                    app.preferencesRepository,
                                ),
                            )
                            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()

                            // One NowPlayingViewModel instance, shared by the mini-player
                            // and the full Now Playing screen (both are just different
                            // views onto the same PlaybackController.state) — not a
                            // separate ViewModel per screen.
                            val nowPlayingViewModel: NowPlayingViewModel = viewModel(
                                factory = NowPlayingViewModel.Factory(
                                    app.playbackController,
                                    app.favoriteRepository,
                                ),
                            )
                            val playbackState by nowPlayingViewModel.uiState.collectAsStateWithLifecycle()

                            val navController = rememberNavController()
                            val currentRoute = navController.currentBackStackEntryAsState()
                                .value?.destination?.route

                            val context = LocalContext.current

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
                                    app.playbackController.restoreLastPlayedState(loaded.tracks)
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

                            Scaffold(
                                topBar = {
                                    when (currentRoute) {
                                        ROUTE_LIBRARY -> TopAppBar(
                                            title = { Text(stringResource(R.string.app_name)) },
                                            actions = {
                                                var showSortMenu by remember { mutableStateOf(false) }
                                                Box {
                                                    IconButton(onClick = { showSortMenu = true }) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                                            contentDescription = stringResource(
                                                                R.string.library_sort_content_description,
                                                            ),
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
                                                        val currentSortOrder =
                                                            (libraryState as? LibraryUiState.Loaded)?.sortOrder
                                                        sortOptions.forEach { (sortOrder, labelRes) ->
                                                            val isSelected = sortOrder == currentSortOrder
                                                            DropdownMenuItem(
                                                                text = { Text(stringResource(labelRes)) },
                                                                onClick = {
                                                                    showSortMenu = false
                                                                    libraryViewModel.onSortOrderChange(sortOrder)
                                                                },
                                                                // The check is visual only (null contentDescription,
                                                                // like AddToPlaylistSheet's); `selected` semantics is
                                                                // what tells TalkBack which sort is active.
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
                                                IconButton(onClick = { navController.navigate(ROUTE_SEARCH) }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Search,
                                                        contentDescription = stringResource(
                                                            R.string.nav_search_content_description,
                                                        ),
                                                    )
                                                }
                                                IconButton(onClick = { navController.navigate(ROUTE_FAVORITES) }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Favorite,
                                                        contentDescription = stringResource(
                                                            R.string.nav_favorites_content_description,
                                                        ),
                                                    )
                                                }
                                                IconButton(onClick = { navController.navigate(ROUTE_PLAYLISTS) }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                        contentDescription = stringResource(
                                                            R.string.nav_playlists_content_description,
                                                        ),
                                                    )
                                                }
                                            },
                                        )
                                        ROUTE_PLAYLISTS, ROUTE_FAVORITES, ROUTE_SEARCH, ROUTE_QUEUE -> TopAppBar(
                                            title = {},
                                            navigationIcon = {
                                                IconButton(onClick = { navController.popBackStack() }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(
                                                            R.string.nav_back_content_description,
                                                        ),
                                                    )
                                                }
                                            },
                                        )
                                        ROUTE_NOW_PLAYING -> TopAppBar(
                                            title = {},
                                            navigationIcon = {
                                                IconButton(onClick = { navController.popBackStack() }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(
                                                            R.string.nav_back_content_description,
                                                        ),
                                                    )
                                                }
                                            },
                                            actions = {
                                                IconButton(onClick = { navController.navigate(ROUTE_QUEUE) }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                                        contentDescription = stringResource(
                                                            R.string.nav_queue_content_description,
                                                        ),
                                                    )
                                                }
                                            },
                                        )
                                        else -> if (currentRoute?.startsWith("playlistDetail/") == true) {
                                            TopAppBar(
                                                title = {},
                                                navigationIcon = {
                                                    IconButton(onClick = { navController.popBackStack() }) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                            contentDescription = stringResource(
                                                                R.string.nav_back_content_description,
                                                            ),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    }
                                },
                                bottomBar = {
                                    if (shouldShowMiniPlayer(currentRoute, playbackState.playback.currentTrack != null)) {
                                        MiniPlayer(
                                            state = playbackState.playback,
                                            onPlayPauseClick = nowPlayingViewModel::onPlayPauseClick,
                                            onClick = {
                                                navController.navigate(ROUTE_NOW_PLAYING) {
                                                    launchSingleTop = true
                                                }
                                            },
                                        )
                                    }
                                },
                            ) { innerPadding ->
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_LIBRARY,
                                    modifier = Modifier.padding(innerPadding),
                                ) {
                                    composable(ROUTE_LIBRARY) {
                                        LibraryScreen(
                                            state = libraryState,
                                            onTrackClick = { index ->
                                                // playQueue hands the whole tapped list to
                                                // the controller as the new queue, starting
                                                // at the tapped index — the controller, not
                                                // this screen, owns "what plays next" per
                                                // docs/ARCHITECTURE.md.
                                                val loaded = libraryState as? LibraryUiState.Loaded
                                                loaded?.let {
                                                    app.playbackController.playQueue(it.tracks, index)
                                                }
                                            },
                                            onAddToPlaylistClick = { index ->
                                                val loaded = libraryState as? LibraryUiState.Loaded
                                                addToPlaylistTrackId = loaded?.tracks?.getOrNull(index)?.id
                                            },
                                            onPlayNextClick = libraryViewModel::onPlayNextClick,
                                            onToggleFavoriteClick = { index ->
                                                val loaded = libraryState as? LibraryUiState.Loaded
                                                loaded?.tracks?.getOrNull(index)?.id?.let { trackId ->
                                                    libraryViewModel.onToggleFavorite(trackId)
                                                }
                                            },
                                            onFavoritesOnlyChange = libraryViewModel::onFavoritesOnlyChange,
                                        )
                                    }
                                    composable(ROUTE_NOW_PLAYING) {
                                        NowPlayingScreen(
                                            state = playbackState,
                                            onPlayPauseClick = nowPlayingViewModel::onPlayPauseClick,
                                            onSkipNextClick = nowPlayingViewModel::onSkipNextClick,
                                            onSkipPreviousClick = nowPlayingViewModel::onSkipPreviousClick,
                                            onSeek = nowPlayingViewModel::onSeek,
                                            onShuffleClick = nowPlayingViewModel::onShuffleClick,
                                            onRepeatClick = nowPlayingViewModel::onRepeatClick,
                                            onToggleFavoriteClick = nowPlayingViewModel::onToggleFavoriteClick,
                                        )
                                    }
                                    composable(ROUTE_QUEUE) {
                                        val queueViewModel: QueueViewModel = viewModel(
                                            factory = QueueViewModel.Factory(app.playbackController),
                                        )
                                        val queueState by queueViewModel.uiState.collectAsStateWithLifecycle()
                                        QueueScreen(
                                            state = queueState,
                                            onQueueItemClick = queueViewModel::onQueueItemClick,
                                            onReorder = queueViewModel::onReorder,
                                            onRemove = queueViewModel::onRemove,
                                        )
                                    }
                                    composable(ROUTE_FAVORITES) {
                                        val favoritesViewModel: FavoritesViewModel = viewModel(
                                            factory = FavoritesViewModel.Factory(
                                                app.favoriteRepository,
                                                app.playbackController,
                                            ),
                                        )
                                        val favoritesState by favoritesViewModel.uiState.collectAsStateWithLifecycle()
                                        FavoritesScreen(
                                            state = favoritesState,
                                            onTrackClick = { index ->
                                                // Same "hand the whole tapped list to the
                                                // controller as the new queue" pattern as the
                                                // library screen — the favorites list is its
                                                // own queue source, not a filtered view of the
                                                // library's.
                                                val loaded = favoritesState as? FavoritesUiState.Loaded
                                                loaded?.let {
                                                    app.playbackController.playQueue(it.tracks, index)
                                                }
                                            },
                                            onPlayNextClick = favoritesViewModel::onPlayNextClick,
                                            onToggleFavoriteClick = { index ->
                                                val loaded = favoritesState as? FavoritesUiState.Loaded
                                                loaded?.tracks?.getOrNull(index)?.id?.let { trackId ->
                                                    favoritesViewModel.onToggleFavorite(trackId)
                                                }
                                            },
                                        )
                                    }
                                    composable(ROUTE_SEARCH) {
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
                                            query = searchViewModel.queryText,
                                            onQueryChange = searchViewModel::onQueryChange,
                                            onTrackClick = { index ->
                                                // Same "hand the whole tapped list to the
                                                // controller as the new queue" pattern as the
                                                // library and favorites screens — search
                                                // results are their own queue source, not a
                                                // filtered view of the library's.
                                                val loaded = searchState as? SearchUiState.Loaded
                                                loaded?.let {
                                                    app.playbackController.playQueue(it.results, index)
                                                }
                                            },
                                            onAddToPlaylistClick = { index ->
                                                val loaded = searchState as? SearchUiState.Loaded
                                                addToPlaylistTrackId = loaded?.results?.getOrNull(index)?.id
                                            },
                                            onPlayNextClick = searchViewModel::onPlayNextClick,
                                            onToggleFavoriteClick = { index ->
                                                val loaded = searchState as? SearchUiState.Loaded
                                                loaded?.results?.getOrNull(index)?.id?.let { trackId ->
                                                    searchViewModel.onToggleFavorite(trackId)
                                                }
                                            },
                                        )
                                    }
                                    composable(ROUTE_PLAYLISTS) {
                                        val playlistsViewModel: PlaylistsViewModel = viewModel(
                                            factory = PlaylistsViewModel.Factory(app.playlistRepository),
                                        )
                                        val playlistsState by playlistsViewModel.uiState.collectAsStateWithLifecycle()
                                        PlaylistsScreen(
                                            state = playlistsState,
                                            onPlaylistClick = { playlistId ->
                                                navController.navigate(playlistDetailRoute(playlistId))
                                            },
                                            onCreateConfirm = playlistsViewModel::onCreatePlaylist,
                                            onRenameConfirm = playlistsViewModel::onRenamePlaylist,
                                            onDeleteConfirm = playlistsViewModel::onDeletePlaylist,
                                            onPinClick = playlistsViewModel::onPinClick,
                                            onUnpinClick = playlistsViewModel::onUnpinClick,
                                        )
                                    }
                                    composable(
                                        route = ROUTE_PLAYLIST_DETAIL_PATTERN,
                                        arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                                    ) { backStackEntry ->
                                        val playlistId = backStackEntry.arguments?.getLong("playlistId")
                                        if (playlistId != null) {
                                            val playlistDetailViewModel: PlaylistDetailViewModel = viewModel(
                                                key = "playlistDetail_$playlistId",
                                                factory = PlaylistDetailViewModel.Factory(
                                                    playlistId,
                                                    app.playlistRepository,
                                                ),
                                            )
                                            val detailState by playlistDetailViewModel.uiState
                                                .collectAsStateWithLifecycle()
                                            PlaylistDetailScreen(
                                                state = detailState,
                                                onReorder = playlistDetailViewModel::onReorder,
                                                // Back to the Playlists list (not a bare pop): if the
                                                // user already backed out, this is a no-op instead of
                                                // popping the screen underneath it.
                                                onNotFound = {
                                                    navController.popBackStack(
                                                        ROUTE_PLAYLISTS,
                                                        inclusive = false,
                                                    )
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
                                }
                            }

                            // Add-to-playlist sheet — hosted here (spans every screen
                            // above), not as a NavHost destination, since it's a modal
                            // overlay a track's overflow menu can open regardless of
                            // which screen is currently showing underneath it.
                            val trackId = addToPlaylistTrackId
                            if (trackId != null) {
                                val addToPlaylistViewModel: AddToPlaylistViewModel = viewModel(
                                    key = "addToPlaylist_$trackId",
                                    factory = AddToPlaylistViewModel.Factory(trackId, app.playlistRepository),
                                )
                                val addToPlaylistState by addToPlaylistViewModel.uiState.collectAsStateWithLifecycle()
                                val sheetState = rememberModalBottomSheetState()
                                // ModalBottomSheet renders in its own window, layered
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
                                            is AddToPlaylistEvent.Added -> context.getString(
                                                R.string.add_to_playlist_added_toast,
                                                event.playlistName,
                                            )
                                            is AddToPlaylistEvent.Removed -> context.getString(
                                                R.string.add_to_playlist_removed_toast,
                                                event.playlistName,
                                            )
                                        }
                                        sheetSnackbarHostState.showSnackbar(message)
                                    }
                                }

                                ModalBottomSheet(
                                    onDismissRequest = { addToPlaylistTrackId = null },
                                    sheetState = sheetState,
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        AddToPlaylistSheetContent(
                                            state = addToPlaylistState,
                                            onToggle = addToPlaylistViewModel::onToggle,
                                            onCreateAndAdd = addToPlaylistViewModel::onCreateAndAdd,
                                        )
                                        SnackbarHost(
                                            hostState = sheetSnackbarHostState,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 16.dp),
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
                }
            }
        }
    }

    private fun isPermissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}
