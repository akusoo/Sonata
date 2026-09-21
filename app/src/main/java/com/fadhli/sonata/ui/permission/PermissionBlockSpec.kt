package com.fadhli.sonata.ui.permission

import androidx.annotation.StringRes
import com.fadhli.sonata.R

/**
 * Which action button to show in a permission Empty Block: asking for access
 * or directing to Settings (when permanently denied).
 */
internal enum class PermissionAction {
    ALLOW_ACCESS,
    OPEN_SETTINGS,
}

/**
 * Specifies the text and action for a permission Empty Block, keyed to a
 * particular [LibraryPermissionUiState.NotGranted] variant.
 *
 * @param titleRes string resource ID for the block's headline
 * @param bodyRes string resource ID for the block's body text
 * @param buttonRes string resource ID for the block's action button
 * @param action which button action to take (Allow access or Open Settings)
 */
internal data class PermissionBlockSpec(
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
    @param:StringRes val buttonRes: Int,
    val action: PermissionAction,
)

/**
 * Maps a [LibraryPermissionUiState.NotGranted] variant to the appropriate
 * [PermissionBlockSpec], selecting the text and action for that variant.
 *
 * @param state the permission state variant
 * @return the specification for that variant's block
 */
internal fun permissionBlockSpec(state: LibraryPermissionUiState.NotGranted): PermissionBlockSpec = when (state) {
    LibraryPermissionUiState.NotGranted.NotRequested -> PermissionBlockSpec(
        titleRes = R.string.permission_not_requested_title,
        bodyRes = R.string.permission_not_requested_body,
        buttonRes = R.string.permission_not_requested_button,
        action = PermissionAction.ALLOW_ACCESS,
    )
    LibraryPermissionUiState.NotGranted.RationaleNeeded -> PermissionBlockSpec(
        titleRes = R.string.permission_rationale_needed_title,
        bodyRes = R.string.permission_rationale_needed_body,
        buttonRes = R.string.permission_rationale_needed_button,
        action = PermissionAction.ALLOW_ACCESS,
    )
    LibraryPermissionUiState.NotGranted.PermanentlyDenied -> PermissionBlockSpec(
        titleRes = R.string.permission_permanently_denied_title,
        bodyRes = R.string.permission_permanently_denied_body,
        buttonRes = R.string.permission_permanently_denied_button,
        action = PermissionAction.OPEN_SETTINGS,
    )
}
