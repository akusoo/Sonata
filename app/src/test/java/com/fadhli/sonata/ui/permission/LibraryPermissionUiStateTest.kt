package com.fadhli.sonata.ui.permission

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [LibraryPermissionUiState.resolve]'s truth table: the mapping
 * from OS permission signals (granted, shouldShowRationale) and our
 * persisted hasRequestedBefore flag to the four possible UI states.
 */
class LibraryPermissionUiStateTest {

    // ==================== granted = true (always Granted, regardless of other flags) ====================

    @Test
    fun `resolve grants when granted is true, regardless of shouldShowRationale`() {
        val state = LibraryPermissionUiState.resolve(
            granted = true,
            shouldShowRationale = false,
            hasRequestedBefore = false,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.Granted)
    }

    @Test
    fun `resolve grants when granted is true and shouldShowRationale is true`() {
        val state = LibraryPermissionUiState.resolve(
            granted = true,
            shouldShowRationale = true,
            hasRequestedBefore = false,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.Granted)
    }

    @Test
    fun `resolve grants when granted is true and hasRequestedBefore is true`() {
        val state = LibraryPermissionUiState.resolve(
            granted = true,
            shouldShowRationale = false,
            hasRequestedBefore = true,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.Granted)
    }

    @Test
    fun `resolve grants when granted is true with all flags true`() {
        val state = LibraryPermissionUiState.resolve(
            granted = true,
            shouldShowRationale = true,
            hasRequestedBefore = true,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.Granted)
    }

    // ==================== granted = false, shouldShowRationale = true (always RationaleNeeded) ====================

    @Test
    fun `resolve returns RationaleNeeded when shouldShowRationale is true, regardless of hasRequestedBefore`() {
        val state = LibraryPermissionUiState.resolve(
            granted = false,
            shouldShowRationale = true,
            hasRequestedBefore = false,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.NotGranted.RationaleNeeded)
    }

    @Test
    fun `resolve returns RationaleNeeded when shouldShowRationale is true and hasRequestedBefore is true`() {
        val state = LibraryPermissionUiState.resolve(
            granted = false,
            shouldShowRationale = true,
            hasRequestedBefore = true,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.NotGranted.RationaleNeeded)
    }

    // ==================== granted = false, shouldShowRationale = false, hasRequestedBefore = true (PermanentlyDenied) ====================

    @Test
    fun `resolve returns PermanentlyDenied when not granted, no rationale needed, and previously requested`() {
        val state = LibraryPermissionUiState.resolve(
            granted = false,
            shouldShowRationale = false,
            hasRequestedBefore = true,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
    }

    // ==================== granted = false, shouldShowRationale = false, hasRequestedBefore = false (NotRequested) ====================

    @Test
    fun `resolve returns NotRequested when not granted, no rationale, and never requested before`() {
        val state = LibraryPermissionUiState.resolve(
            granted = false,
            shouldShowRationale = false,
            hasRequestedBefore = false,
        )
        assertThat(state).isEqualTo(LibraryPermissionUiState.NotGranted.NotRequested)
    }

    // ==================== NotGranted sealed type behavior ====================

    @Test
    fun `NotGranted states are distinct subtypes of LibraryPermissionUiState`() {
        val notRequested: LibraryPermissionUiState = LibraryPermissionUiState.NotGranted.NotRequested
        val rationaleNeeded: LibraryPermissionUiState = LibraryPermissionUiState.NotGranted.RationaleNeeded
        val permanentlyDenied: LibraryPermissionUiState = LibraryPermissionUiState.NotGranted.PermanentlyDenied

        assertThat(notRequested).isInstanceOf(LibraryPermissionUiState.NotGranted::class.java)
        assertThat(rationaleNeeded).isInstanceOf(LibraryPermissionUiState.NotGranted::class.java)
        assertThat(permanentlyDenied).isInstanceOf(LibraryPermissionUiState.NotGranted::class.java)

        assertThat(notRequested).isNotEqualTo(rationaleNeeded)
        assertThat(rationaleNeeded).isNotEqualTo(permanentlyDenied)
        assertThat(permanentlyDenied).isNotEqualTo(notRequested)
    }
}
