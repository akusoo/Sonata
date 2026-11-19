package com.fadhli.sonata.ui.playlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.ConfirmationDialogSurface
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.StartEllipsisText
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.UnderlineTextField
import com.fadhli.sonata.ui.common.truncateWithEllipsis
import kotlinx.coroutines.delay
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/** Tallest the "show" list of not-found lines gets before it scrolls inside the dialog. */
private const val NOT_FOUND_LIST_MAX_HEIGHT_DP = 160

/** Longest playlist name echoed in the conflict dialog's body before it is cut with an ellipsis. */
private const val CONFLICT_NAME_MAX_CHARS = 48

/** The reading loader appears only after this, so a quick read never flashes a dialog. */
private const val READING_LOADER_DELAY_MS = 250L

/**
 * The M3U import dialogs on the Lists screen (i55-b). Stateful only in that it reads [viewModel]: it shows the
 * dialog for whatever [M3uViewModel.uiState] is, and nothing for [M3uUiState.Idle]. The dialogs themselves are
 * the stateless composables below, which take plain parameters.
 *
 * Reading [M3uViewModel.nameText] here, not in the caller, means a keystroke recomposes only this host.
 */
@Composable
fun M3uImportDialogHost(viewModel: M3uViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    when (val current = state) {
        M3uUiState.Idle -> Unit
        M3uUiState.Reading -> M3uReadingDialog()
        is M3uUiState.Preview -> M3uPreviewDialog(
            name = viewModel.nameText,
            onNameChange = viewModel::onNameChange,
            songCount = current.preview.matched.size,
            notFoundCount = current.preview.notFound.size,
            notFoundShown = current.notFoundShown,
            notFoundMore = current.notFoundMore,
            onImport = viewModel::onImportClick,
            onCancel = viewModel::onImportCancel,
        )
        is M3uUiState.NoSongs -> M3uNoSongsDialog(onClose = viewModel::onImportCancel)
        is M3uUiState.NameConflict -> M3uConflictDialog(
            name = current.preview.name,
            onReplace = viewModel::onReplaceClick,
            onKeepBoth = viewModel::onKeepBothClick,
            onCancel = viewModel::onConflictCancel,
        )
    }
}

/**
 * The preview: the name field (prefilled from the file, blank blocks "import"), "N songs found", and when
 * [notFoundCount] is above zero "M songs not found" with a "show" toggle that opens the first lines in a short
 * scrolling list ([notFoundShown], then "+K more"). Nothing is written until "import".
 */
@Composable
fun M3uPreviewDialog(
    name: String,
    onNameChange: (String) -> Unit,
    songCount: Int,
    notFoundCount: Int,
    notFoundShown: List<String>,
    notFoundMore: Int,
    onImport: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        M3uPreviewSurface(
            name = name,
            onNameChange = onNameChange,
            songCount = songCount,
            notFoundCount = notFoundCount,
            notFoundShown = notFoundShown,
            notFoundMore = notFoundMore,
            onImport = onImport,
            onCancel = onCancel,
        )
    }
}

/**
 * [M3uPreviewDialog]'s paper chrome without its [Dialog] window (see [ConfirmationDialogSurface] for why the
 * screenshot tests draw it this way). The one place the preview's title, buttons and body are assembled.
 */
@Composable
internal fun M3uPreviewSurface(
    name: String,
    onNameChange: (String) -> Unit,
    songCount: Int,
    notFoundCount: Int,
    notFoundShown: List<String>,
    notFoundMore: Int,
    onImport: () -> Unit,
    onCancel: () -> Unit,
) {
    ConfirmationDialogSurface(
        title = stringResource(R.string.m3u_dialog_title),
        dismissLabel = stringResource(R.string.playlist_dialog_cancel),
        confirmLabel = stringResource(R.string.m3u_preview_import),
        onDismissRequest = onCancel,
        onConfirm = onImport,
        confirmEnabled = name.isNotBlank(),
        content = {
            M3uPreviewContent(
                name = name,
                onNameChange = onNameChange,
                songCount = songCount,
                notFoundCount = notFoundCount,
                notFoundShown = notFoundShown,
                notFoundMore = notFoundMore,
            )
        },
    )
}

/** The preview's body: the name field, the found count and the not-found toggle with its list. */
@Composable
private fun M3uPreviewContent(
    name: String,
    onNameChange: (String) -> Unit,
    songCount: Int,
    notFoundCount: Int,
    notFoundShown: List<String>,
    notFoundMore: Int,
) {
    // Local and ephemeral: the toggle is view state, not something the view model needs.
    var notFoundOpen by rememberSaveable { mutableStateOf(false) }
    val countStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
    Column {
        UnderlineTextField(
            value = name,
            onValueChange = onNameChange,
            label = stringResource(R.string.playlist_name_label),
            placeholder = stringResource(R.string.playlist_name_placeholder),
        )
        Text(
            text = pluralStringResource(R.plurals.m3u_preview_found, songCount, songCount),
            style = countStyle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 20.dp),
        )
        if (notFoundCount > 0) {
            Text(
                text = pluralStringResource(R.plurals.m3u_preview_not_found, notFoundCount, notFoundCount),
                style = countStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            // The button pads its label by 8dp; pull it back so the label lines up with the text above.
            UnderlineButton(
                text = stringResource(if (notFoundOpen) R.string.m3u_preview_hide else R.string.m3u_preview_show),
                onClick = { notFoundOpen = !notFoundOpen },
                style = UnderlineButtonStyle.Muted,
                contentDescription = stringResource(
                    if (notFoundOpen) {
                        R.string.m3u_preview_hide_content_description
                    } else {
                        R.string.m3u_preview_show_content_description
                    },
                ),
                modifier = Modifier.offset(x = (-8).dp),
            )
            AnimatedVisibility(visible = notFoundOpen) {
                NotFoundList(lines = notFoundShown, more = notFoundMore)
            }
        }
    }
}

/** The "show" list: the first lines of [lines], paths cut at the start so the file name stays readable. */
@Composable
private fun NotFoundList(lines: List<String>, more: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .heightIn(max = NOT_FOUND_LIST_MAX_HEIGHT_DP.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        lines.forEach { line ->
            StartEllipsisText(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            )
        }
        if (more > 0) {
            Text(
                text = stringResource(R.string.m3u_preview_more, more),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** N = 0: no songs from the file are on the phone. One button, "close", and nothing is written. */
@Composable
fun M3uNoSongsDialog(onClose: () -> Unit) {
    ConfirmationDialog(
        title = stringResource(R.string.m3u_dialog_title),
        body = stringResource(R.string.m3u_no_songs_body),
        dismissLabel = null,
        confirmLabel = stringResource(R.string.sheet_close),
        onDismissRequest = onClose,
        onConfirm = onClose,
    )
}

/**
 * The name is taken: "replace" (swaps the existing playlist's songs, keeps its name and pin; the destructive
 * choice, so it is the accent button), "keep both" (saves as the first free "name (n)") or "cancel" (back to the
 * preview). Nothing is written by "cancel".
 */
@Composable
fun M3uConflictDialog(
    name: String,
    onReplace: () -> Unit,
    onKeepBoth: () -> Unit,
    onCancel: () -> Unit,
) {
    ConfirmationDialog(
        title = stringResource(R.string.m3u_dialog_title),
        body = stringResource(
            R.string.m3u_conflict_body,
            truncateWithEllipsis(name, CONFLICT_NAME_MAX_CHARS),
        ),
        dismissLabel = stringResource(R.string.playlist_dialog_cancel),
        confirmLabel = stringResource(R.string.m3u_conflict_replace),
        onDismissRequest = onCancel,
        onConfirm = onReplace,
        destructive = true,
        secondaryLabel = stringResource(R.string.m3u_conflict_keep_both),
        secondaryStyle = UnderlineButtonStyle.Neutral,
        onSecondary = onKeepBoth,
    )
}

/**
 * The read and match in progress. Shown only after [READING_LOADER_DELAY_MS] and not dismissable (there is no
 * cancel for a read this short). Built on the same paper and square chrome as [ConfirmationDialog].
 */
@Composable
fun M3uReadingDialog() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(READING_LOADER_DELAY_MS)
        visible = true
    }
    if (!visible) return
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
                    text = stringResource(R.string.m3u_dialog_title).uppercase(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                LoadingIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                    caption = stringResource(R.string.m3u_reading_caption),
                )
            }
        }
    }
}
