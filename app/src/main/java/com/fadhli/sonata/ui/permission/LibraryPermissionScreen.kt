package com.fadhli.sonata.ui.permission

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Permission gate screen for the library. Shown when the runtime permission to
 * read audio files from the device's MediaStore is not yet granted: an
 * [EmptyState] whose copy and button come from [permissionBlockSpec] for the
 * [state] variant.
 *
 * - [LibraryPermissionUiState.NotGranted.NotRequested]: First time asking for permission.
 * - [LibraryPermissionUiState.NotGranted.RationaleNeeded]: User denied once; show explanation.
 * - [LibraryPermissionUiState.NotGranted.PermanentlyDenied]: User denied persistently; direct to Settings.
 */
@Composable
fun LibraryPermissionScreen(
    state: LibraryPermissionUiState.NotGranted,
    onAllowAccessClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = permissionBlockSpec(state)
    EmptyState(
        icon = when (state) {
            LibraryPermissionUiState.NotGranted.NotRequested,
            LibraryPermissionUiState.NotGranted.RationaleNeeded -> Icons.Filled.MusicOff
            LibraryPermissionUiState.NotGranted.PermanentlyDenied -> Icons.Filled.Settings
        },
        title = stringResource(spec.titleRes),
        body = stringResource(spec.bodyRes),
        actionLabel = stringResource(spec.buttonRes),
        onAction = when (spec.action) {
            PermissionAction.ALLOW_ACCESS -> onAllowAccessClick
            PermissionAction.OPEN_SETTINGS -> onOpenSettingsClick
        },
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryPermissionScreenNotRequestedPreview() {
    SonataTheme {
        LibraryPermissionScreen(
            state = LibraryPermissionUiState.NotGranted.NotRequested,
            onAllowAccessClick = {},
            onOpenSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryPermissionScreenRationaleNeededPreview() {
    SonataTheme {
        LibraryPermissionScreen(
            state = LibraryPermissionUiState.NotGranted.RationaleNeeded,
            onAllowAccessClick = {},
            onOpenSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryPermissionScreenPermanentlyDeniedPreview() {
    SonataTheme {
        LibraryPermissionScreen(
            state = LibraryPermissionUiState.NotGranted.PermanentlyDenied,
            onAllowAccessClick = {},
            onOpenSettingsClick = {},
        )
    }
}
