package com.fadhli.sonata.ui.crash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.theme.JetBrainsMono

/**
 * "Sonata stopped unexpectedly" (i97-b): the Concept C confirmation frame with the saved report in its content slot.
 *
 * [onCopy] puts the full report on the clipboard (the caller owns the clipboard write); the dialog then stays open and
 * its confirm action reads "copied". [onClose] is the close action, and also back and a tap outside the dialog.
 * The report box is small mono text with a height cap: it scrolls, so a long report never grows the dialog.
 */
@Composable
fun CrashReportDialog(
    report: String,
    onCopy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Once copied, the confirm action reads "copied". Saved, so a rotation does not bring the label back.
    var copied by rememberSaveable { mutableStateOf(false) }

    ConfirmationDialog(
        title = stringResource(R.string.crash_report_title),
        body = stringResource(R.string.crash_report_body),
        dismissLabel = stringResource(R.string.crash_report_close),
        confirmLabel = stringResource(if (copied) R.string.crash_report_copied else R.string.crash_report_copy),
        onDismissRequest = onClose,
        onConfirm = {
            onCopy()
            copied = true
        },
        modifier = modifier,
        content = { CrashReportBox(report) },
    )
}

/** The report itself: JetBrains Mono, small, on the inset paper2 tone, scrolling inside a height cap. */
@Composable
private fun CrashReportBox(report: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .background(colors.surfaceVariant)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
    ) {
        Text(
            text = report,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            ),
            color = colors.onBackground,
        )
    }
}
