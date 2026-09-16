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
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.library.LibraryViewModel
import com.fadhli.sonata.ui.permission.LibraryPermissionScreen
import com.fadhli.sonata.ui.permission.LibraryPermissionUiState
import com.fadhli.sonata.ui.permission.LibraryPermissionViewModel
import com.fadhli.sonata.ui.permission.SharedPrefsPermissionRequestTracker
import com.fadhli.sonata.ui.permission.libraryAudioPermission
import com.fadhli.sonata.ui.theme.SonataTheme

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

                            LibraryScreen(
                                state = libraryState,
                                onTrackClick = { index ->
                                    // playQueue hands the whole tapped list to the
                                    // controller as the new queue, starting at the
                                    // tapped index — the controller, not this screen,
                                    // owns "what plays next" per docs/ARCHITECTURE.md.
                                    val loaded = libraryState as? LibraryUiState.Loaded
                                    loaded?.let { app.playbackController.playQueue(it.tracks, index) }
                                },
                            )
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
