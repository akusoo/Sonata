package com.fadhli.sonata.ui.permission

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Permission gate screen for the library. Shown when the runtime permission to
 * read audio files from the device's MediaStore is not yet granted. Displays
 * different titles, bodies, and button behavior depending on the [state]:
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Icon
        Icon(
            imageVector = when (state) {
                LibraryPermissionUiState.NotGranted.NotRequested -> Icons.Filled.MusicOff
                LibraryPermissionUiState.NotGranted.RationaleNeeded -> Icons.Filled.MusicOff
                LibraryPermissionUiState.NotGranted.PermanentlyDenied -> Icons.Filled.Settings
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )

        // Title
        Text(
            text = stringResource(
                when (state) {
                    LibraryPermissionUiState.NotGranted.NotRequested ->
                        R.string.permission_not_requested_title
                    LibraryPermissionUiState.NotGranted.RationaleNeeded ->
                        R.string.permission_rationale_needed_title
                    LibraryPermissionUiState.NotGranted.PermanentlyDenied ->
                        R.string.permission_permanently_denied_title
                }
            ),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 16.dp),
        )

        // Body
        Text(
            text = stringResource(
                when (state) {
                    LibraryPermissionUiState.NotGranted.NotRequested ->
                        R.string.permission_not_requested_body
                    LibraryPermissionUiState.NotGranted.RationaleNeeded ->
                        R.string.permission_rationale_needed_body
                    LibraryPermissionUiState.NotGranted.PermanentlyDenied ->
                        R.string.permission_permanently_denied_body
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 12.dp),
        )

        // Button
        Button(
            onClick = when (state) {
                LibraryPermissionUiState.NotGranted.NotRequested,
                LibraryPermissionUiState.NotGranted.RationaleNeeded -> onAllowAccessClick
                LibraryPermissionUiState.NotGranted.PermanentlyDenied -> onOpenSettingsClick
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
            ),
            modifier = Modifier.padding(top = 24.dp),
        ) {
            Text(
                text = stringResource(
                    when (state) {
                        LibraryPermissionUiState.NotGranted.NotRequested ->
                            R.string.permission_not_requested_button
                        LibraryPermissionUiState.NotGranted.RationaleNeeded ->
                            R.string.permission_rationale_needed_button
                        LibraryPermissionUiState.NotGranted.PermanentlyDenied ->
                            R.string.permission_permanently_denied_button
                    }
                )
            )
        }
    }
}

@Preview(showBackground = true)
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

@Preview(showBackground = true)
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

@Preview(showBackground = true)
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
