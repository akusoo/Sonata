package com.fadhli.sonata.ui.permission

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Covers [LibraryPermissionViewModel]'s state management logic: initial
 * state derivation from constructor args, [onPermissionChecked] updates,
 * [onRequestLaunched] tracker integration, and re-reading of the tracker's
 * [hasRequestedBefore] flag on each permission check (not caching it at
 * construction time).
 */
class LibraryPermissionViewModelTest {

    // ==================== Initial state derivation ====================

    @Test
    fun `initial uiState is Granted when initially granted`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = true,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.Granted)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial uiState is NotRequested when not granted and never requested`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial uiState is RationaleNeeded when shouldShowRationale is true`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = true,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.RationaleNeeded)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial uiState is PermanentlyDenied when not granted, no rationale, and previously requested`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns true
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ==================== onPermissionChecked behavior ====================

    @Test
    fun `onPermissionChecked updates state to Granted when permission is granted`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)

            viewModel.onPermissionChecked(granted = true, shouldShowRationale = false)

            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.Granted)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPermissionChecked updates state to RationaleNeeded when rationale is needed`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = true,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.Granted)

            viewModel.onPermissionChecked(granted = false, shouldShowRationale = true)

            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.RationaleNeeded)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPermissionChecked updates state to PermanentlyDenied when permission is permanently denied`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns true
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)

            // Permission still denied, rationale still false, tracker still says it was
            // requested before: same resulting state as before, so StateFlow conflates
            // this and doesn't re-emit.
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = false)
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPermissionChecked transitions from NotRequested to PermanentlyDenied when tracker reports it was requested`() = runTest {
        // Simulates the flow: user denies permission, user later returns to the app,
        // and onPermissionChecked is called with permission still denied but now
        // tracker.hasRequestedBefore = true (because it was marked requested between
        // the initial call and now).
        val tracker = mockk<PermissionRequestTracker>(relaxed = true)
        every { tracker.hasRequestedBefore } returns false andThen true

        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)

            // On second check, permission still not granted and no rationale, but now
            // the tracker reports it was requested before, so it should be PermanentlyDenied
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = false)

            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ==================== onRequestLaunched behavior ====================

    @Test
    fun `onRequestLaunched calls markRequested on the tracker`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
            every { markRequested() } just runs
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.onRequestLaunched()

        verify { tracker.markRequested() }
    }

    @Test
    fun `onRequestLaunched can be called multiple times without error`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
            every { markRequested() } just runs
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.onRequestLaunched()
        viewModel.onRequestLaunched()
        viewModel.onRequestLaunched()

        verify(exactly = 3) { tracker.markRequested() }
    }

    // ==================== Integration: onRequestLaunched followed by onPermissionChecked ====================

    @Test
    fun `hasRequestedBefore is re-read from tracker on each onPermissionChecked call`() = runTest {
        // This test verifies that the ViewModel doesn't cache hasRequestedBefore from
        // construction — it re-reads it each time onPermissionChecked is called.
        val tracker = mockk<PermissionRequestTracker>(relaxed = true)

        // Initially, hasRequestedBefore is false
        every { tracker.hasRequestedBefore } returns false

        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)

            // Simulate markRequested being called (e.g., onRequestLaunched was called)
            every { tracker.hasRequestedBefore } returns true

            // When onPermissionChecked is called again, with permission still denied,
            // it should now read hasRequestedBefore as true and transition to
            // PermanentlyDenied
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = false)

            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `typical user flow, not requested then rationale then rationale then granted`() = runTest {
        val tracker = mockk<PermissionRequestTracker> {
            every { hasRequestedBefore } returns false
            every { markRequested() } just runs
        }
        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            // Start at NotRequested
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)

            // User taps "Allow access", which calls onRequestLaunched
            viewModel.onRequestLaunched()

            // System dialog appears, user denies it. App returns and calls
            // onPermissionChecked with shouldShowRationale now true
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = true)
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.RationaleNeeded)

            // User denies again. App returns and checks again.
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = true)
            // Already in RationaleNeeded, so no new emission
            expectNoEvents()

            // Finally, user grants the permission
            viewModel.onPermissionChecked(granted = true, shouldShowRationale = false)
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.Granted)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `typical user flow, not requested then denied then permanently denied`() = runTest {
        val tracker = mockk<PermissionRequestTracker>(relaxed = true)
        every { tracker.hasRequestedBefore } returns false andThen true

        val viewModel = LibraryPermissionViewModel(
            requestTracker = tracker,
            initialGranted = false,
            initialShouldShowRationale = false,
        )

        viewModel.uiState.test {
            // Start at NotRequested
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)

            // User taps "Allow access", which calls onRequestLaunched
            viewModel.onRequestLaunched()

            // System dialog appears, user denies with "Don't ask again"
            // App returns and checks again with shouldShowRationale still false
            // (because "don't ask again" was checked)
            viewModel.onPermissionChecked(granted = false, shouldShowRationale = false)

            // Since hasRequestedBefore is now true, it should transition to PermanentlyDenied
            assertThat(awaitItem()).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
