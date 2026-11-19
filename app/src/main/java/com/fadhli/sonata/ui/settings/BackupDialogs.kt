package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fadhli.sonata.R
import com.fadhli.sonata.data.backup.BackupPreview
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.ConfirmationDialogSurface
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/**
 * The restore dialogs of the Settings screen (i99). Stateful only in that it reads [viewModel]: it shows the dialog
 * for whatever [BackupViewModel.uiState] is, and nothing for [BackupUiState.Idle]. Like the M3U dialogs, the
 * stateless pieces below take plain parameters, and the preview is also exposed as its surface for screenshots.
 */
@Composable
fun BackupDialogHost(viewModel: BackupViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    when (val current = state) {
        BackupUiState.Idle -> Unit
        BackupUiState.Reading -> BackupLoadingDialog(caption = stringResource(R.string.backup_reading_caption))
        BackupUiState.Restoring -> BackupLoadingDialog(caption = stringResource(R.string.backup_restoring_caption))
        is BackupUiState.Preview -> BackupPreviewDialog(
            preview = current.preview,
            onMerge = viewModel::onMergeClick,
            onReplace = viewModel::onReplaceClick,
            onCancel = viewModel::onRestoreCancel,
        )
        is BackupUiState.ConfirmReplace -> BackupReplaceDialog(
            onConfirm = viewModel::onReplaceConfirm,
            onCancel = viewModel::onRestoreCancel,
        )
    }
}

/** The preview: what the file would restore, with "Cancel", "Replace" (the destructive choice) and "Merge". */
@Composable
fun BackupPreviewDialog(
    preview: BackupPreview,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        BackupPreviewSurface(preview = preview, onMerge = onMerge, onReplace = onReplace, onCancel = onCancel)
    }
}

/**
 * [BackupPreviewDialog]'s paper chrome without its [Dialog] window (see [ConfirmationDialogSurface] for why the
 * screenshot tests draw it this way).
 */
@Composable
internal fun BackupPreviewSurface(
    preview: BackupPreview,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit,
) {
    ConfirmationDialogSurface(
        title = stringResource(R.string.backup_dialog_title),
        dismissLabel = stringResource(R.string.backup_cancel),
        confirmLabel = stringResource(R.string.backup_preview_merge),
        onDismissRequest = onCancel,
        onConfirm = onMerge,
        // No song matched (empty or unscanned library): "Replace" would wipe the data and restore nothing, so hide it.
        secondaryLabel = if (preview.tracks.matched == 0 && preview.tracks.notFound > 0) null
        else stringResource(R.string.backup_preview_replace),
        secondaryStyle = UnderlineButtonStyle.Destructive,
        onSecondary = onReplace,
        content = { BackupPreviewContent(preview) },
    )
}

/** The preview's body: one count line per kind, the settings note when the file has settings, and the skip note. */
@Composable
private fun BackupPreviewContent(preview: BackupPreview) {
    val countStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
    val colors = MaterialTheme.colorScheme
    Column {
        Text(
            text = stringResource(R.string.backup_preview_favorites, preview.favorites.matched, preview.favorites.notFound),
            style = countStyle,
            color = colors.onBackground,
        )
        Text(
            text = stringResource(
                R.string.backup_preview_playlists,
                preview.playlistCount,
                preview.playlistTracks.matched,
                preview.playlistTracks.notFound,
            ),
            style = countStyle,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = stringResource(R.string.backup_preview_ratings, preview.ratings.matched, preview.ratings.notFound),
            style = countStyle,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = stringResource(
                R.string.backup_preview_play_counts,
                preview.playCounts.matched,
                preview.playCounts.notFound,
            ),
            style = countStyle,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = stringResource(R.string.backup_preview_listens, preview.listens.matched, preview.listens.notFound),
            style = countStyle,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (preview.hasSettings) {
            Text(
                text = stringResource(R.string.backup_preview_settings),
                style = countStyle,
                color = colors.primary,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        Text(
            text = stringResource(R.string.backup_preview_note),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

/**
 * "Replace" asked a second time: names what the replace deletes (favorites, playlists, ratings, play counts and
 * listening history), in the accent, then what refills them. "Replace" is the destructive button; "Cancel" backs out.
 */
@Composable
fun BackupReplaceDialog(
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        BackupReplaceSurface(onConfirm = onConfirm, onCancel = onCancel)
    }
}

@Composable
internal fun BackupReplaceSurface(
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    ConfirmationDialogSurface(
        title = stringResource(R.string.backup_replace_title),
        dismissLabel = stringResource(R.string.backup_cancel),
        confirmLabel = stringResource(R.string.backup_replace_confirm),
        onDismissRequest = onCancel,
        onConfirm = onConfirm,
        destructive = true,
        content = {
            Column {
                Text(
                    text = stringResource(R.string.backup_replace_deletes),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.backup_replace_refill),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
    )
}

/** A read or a write in progress. Not dismissable: there is no cancel for work this short. */
@Composable
private fun BackupLoadingDialog(caption: String) {
    Dialog(onDismissRequest = {}) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = LocalSonataExtraColors.current.raised,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.backup_dialog_title).uppercase(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                LoadingIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                    caption = caption,
                )
            }
        }
    }
}
