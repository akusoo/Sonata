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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.library.LibraryViewModel
import com.fadhli.sonata.ui.nowplaying.MiniPlayer
import com.fadhli.sonata.ui.nowplaying.NowPlayingScreen
import com.fadhli.sonata.ui.nowplaying.NowPlayingViewModel
import com.fadhli.sonata.ui.permission.LibraryPermissionScreen
import com.fadhli.sonata.ui.permission.LibraryPermissionUiState
import com.fadhli.sonata.ui.permission.LibraryPermissionViewModel
import com.fadhli.sonata.ui.permission.SharedPrefsPermissionRequestTracker
import com.fadhli.sonata.ui.permission.libraryAudioPermission
import com.fadhli.sonata.ui.theme.SonataTheme

/** Navigation destinations reachable once the library permission is granted. */
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_NOW_PLAYING = "nowPlaying"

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
                                factory = LibraryViewModel.Factory(app.mediaLibraryRepository),
                            )
                            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()

                            // One NowPlayingViewModel instance, shared by the mini-player
                            // and the full Now Playing screen (both are just different
                            // views onto the same PlaybackController.state) — not a
                            // separate ViewModel per screen.
                            val nowPlayingViewModel: NowPlayingViewModel = viewModel(
                                factory = NowPlayingViewModel.Factory(app.playbackController),
                            )
                            val playbackState by nowPlayingViewModel.uiState.collectAsStateWithLifecycle()

                            val navController = rememberNavController()
                            val currentRoute = navController.currentBackStackEntryAsState()
                                .value?.destination?.route

                            Scaffold(
                                bottomBar = {
                                    if (shouldShowMiniPlayer(currentRoute, playbackState.currentTrack != null)) {
                                        MiniPlayer(
                                            state = playbackState,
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
