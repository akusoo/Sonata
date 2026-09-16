package com.fadhli.sonata.ui.permission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Drives [LibraryPermissionUiState]. Deliberately has no Activity/Context
 * dependency in the transition logic itself — only an Activity can call
 * `ActivityCompat.shouldShowRequestPermissionRationale`, so `MainActivity`
 * computes that (and the granted check) and hands the result in via
 * [onPermissionChecked]. Keeps the actual decision logic unit-testable
 * without Robolectric or a real Activity.
 *
 * Seeded with the initial OS signals (rather than starting from a guessed
 * default and correcting one frame later) so there's no flash of the wrong
 * empty state on cold start.
 */
class LibraryPermissionViewModel(
    private val requestTracker: PermissionRequestTracker,
    initialGranted: Boolean,
    initialShouldShowRationale: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LibraryPermissionUiState.resolve(
            granted = initialGranted,
            shouldShowRationale = initialShouldShowRationale,
            hasRequestedBefore = requestTracker.hasRequestedBefore,
        )
    )
    val uiState: StateFlow<LibraryPermissionUiState> = _uiState.asStateFlow()

    /**
     * Call with fresh OS signals whenever the permission state might have
     * changed: after the system dialog's result, and when the app resumes
     * (e.g. returning from Settings).
     */
    fun onPermissionChecked(granted: Boolean, shouldShowRationale: Boolean) {
        _uiState.value = LibraryPermissionUiState.resolve(
            granted = granted,
            shouldShowRationale = shouldShowRationale,
            hasRequestedBefore = requestTracker.hasRequestedBefore,
        )
    }

    /** Call right before launching the system permission dialog. */
    fun onRequestLaunched() {
        requestTracker.markRequested()
    }

    class Factory(
        private val requestTracker: PermissionRequestTracker,
        private val initialGranted: Boolean,
        private val initialShouldShowRationale: Boolean,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryPermissionViewModel(
                requestTracker = requestTracker,
                initialGranted = initialGranted,
                initialShouldShowRationale = initialShouldShowRationale,
            ) as T
        }
    }
}
