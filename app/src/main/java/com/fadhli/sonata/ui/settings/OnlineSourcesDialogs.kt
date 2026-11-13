package com.fadhli.sonata.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.ConfirmationDialogSurface

/**
 * The two dialogs of the Online sources rows (i116-b). They use the same paper chrome as every other confirmation
 * ([ConfirmationDialogSurface]); the stateless wrappers below only pick the copy. Like the backup dialogs, each one is
 * also exposed as its surface so the screenshot tests can draw it without a [Dialog] window.
 */

/**
 * The one-time explainer, shown before the first turn-on: what is sent, to whom, what is never sent, and what covers
 * are used for. "Turn on" saves the switch on; "Cancel" leaves it off.
 */
@Composable
fun OnlineExplainerDialog(onTurnOn: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        OnlineExplainerSurface(onTurnOn = onTurnOn, onCancel = onCancel)
    }
}

/** [OnlineExplainerDialog]'s paper chrome without its [Dialog] window. */
@Composable
internal fun OnlineExplainerSurface(onTurnOn: () -> Unit, onCancel: () -> Unit) {
    ConfirmationDialogSurface(
        title = stringResource(R.string.settings_online_explainer_title),
        body = stringResource(R.string.settings_online_explainer_body),
        dismissLabel = stringResource(R.string.settings_online_dialog_cancel),
        confirmLabel = stringResource(R.string.settings_online_explainer_turn_on),
        onDismissRequest = onCancel,
        onConfirm = onTurnOn,
    )
}

/** "Clear online data": the destructive confirmation. Nothing is cleared until its confirm. */
@Composable
fun ClearOnlineDataDialog(onConfirm: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        ClearOnlineDataSurface(onConfirm = onConfirm, onCancel = onCancel)
    }
}

/** [ClearOnlineDataDialog]'s paper chrome without its [Dialog] window. */
@Composable
internal fun ClearOnlineDataSurface(onConfirm: () -> Unit, onCancel: () -> Unit) {
    ConfirmationDialogSurface(
        title = stringResource(R.string.settings_clear_online_data_title),
        body = stringResource(R.string.settings_clear_online_data_body),
        dismissLabel = stringResource(R.string.settings_online_dialog_cancel),
        confirmLabel = stringResource(R.string.settings_clear_online_data_confirm),
        onDismissRequest = onCancel,
        onConfirm = onConfirm,
        destructive = true,
    )
}
