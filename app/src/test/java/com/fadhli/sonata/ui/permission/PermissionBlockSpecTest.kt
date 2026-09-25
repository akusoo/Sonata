package com.fadhli.sonata.ui.permission

import com.fadhli.sonata.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [permissionBlockSpec]'s mapping of each [LibraryPermissionUiState.NotGranted]
 * variant to the correct copy (string resource IDs) and action (Allow access or Open Settings).
 */
class PermissionBlockSpecTest {

    // ==================== NotRequested variant ====================

    @Test
    fun `NotRequested maps to ALLOW_ACCESS action`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        assertThat(spec.action).isEqualTo(PermissionAction.ALLOW_ACCESS)
    }

    @Test
    fun `NotRequested maps to correct title resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        assertThat(spec.titleRes).isEqualTo(R.string.permission_not_requested_title)
    }

    @Test
    fun `NotRequested maps to correct body resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        assertThat(spec.bodyRes).isEqualTo(R.string.permission_not_requested_body)
    }

    @Test
    fun `NotRequested maps to correct button resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        assertThat(spec.buttonRes).isEqualTo(R.string.permission_not_requested_button)
    }

    // ==================== RationaleNeeded variant ====================

    @Test
    fun `RationaleNeeded maps to ALLOW_ACCESS action`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        assertThat(spec.action).isEqualTo(PermissionAction.ALLOW_ACCESS)
    }

    @Test
    fun `RationaleNeeded maps to correct title resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        assertThat(spec.titleRes).isEqualTo(R.string.permission_rationale_needed_title)
    }

    @Test
    fun `RationaleNeeded maps to correct body resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        assertThat(spec.bodyRes).isEqualTo(R.string.permission_rationale_needed_body)
    }

    @Test
    fun `RationaleNeeded maps to correct button resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        assertThat(spec.buttonRes).isEqualTo(R.string.permission_rationale_needed_button)
    }

    // ==================== PermanentlyDenied variant ====================

    @Test
    fun `PermanentlyDenied maps to OPEN_SETTINGS action`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
        assertThat(spec.action).isEqualTo(PermissionAction.OPEN_SETTINGS)
    }

    @Test
    fun `PermanentlyDenied maps to correct title resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
        assertThat(spec.titleRes).isEqualTo(R.string.permission_permanently_denied_title)
    }

    @Test
    fun `PermanentlyDenied maps to correct body resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
        assertThat(spec.bodyRes).isEqualTo(R.string.permission_permanently_denied_body)
    }

    @Test
    fun `PermanentlyDenied maps to correct button resource ID`() {
        val spec = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)
        assertThat(spec.buttonRes).isEqualTo(R.string.permission_permanently_denied_button)
    }

    // ==================== Cross-variant assertions ====================

    @Test
    fun `all three variants have distinct title resource IDs`() {
        val notRequested = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        val rationaleNeeded = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        val permanentlyDenied = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)

        val titles = setOf(notRequested.titleRes, rationaleNeeded.titleRes, permanentlyDenied.titleRes)
        assertThat(titles).hasSize(3) // All distinct
    }

    @Test
    fun `both non-permanent variants ask for access`() {
        val notRequested = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        val rationaleNeeded = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)

        assertThat(notRequested.action).isEqualTo(PermissionAction.ALLOW_ACCESS)
        assertThat(rationaleNeeded.action).isEqualTo(PermissionAction.ALLOW_ACCESS)
    }

    @Test
    fun `only PermanentlyDenied variant opens Settings`() {
        val notRequested = permissionBlockSpec(LibraryPermissionUiState.NotGranted.NotRequested)
        val rationaleNeeded = permissionBlockSpec(LibraryPermissionUiState.NotGranted.RationaleNeeded)
        val permanentlyDenied = permissionBlockSpec(LibraryPermissionUiState.NotGranted.PermanentlyDenied)

        assertThat(notRequested.action).isNotEqualTo(PermissionAction.OPEN_SETTINGS)
        assertThat(rationaleNeeded.action).isNotEqualTo(PermissionAction.OPEN_SETTINGS)
        assertThat(permanentlyDenied.action).isEqualTo(PermissionAction.OPEN_SETTINGS)
    }
}
