package com.fadhli.sonata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Concept C confirmation dialog, replacing the stock Material3 `AlertDialog`.
 *
 * Built on the app `background` (plain paper), not `AlertDialog`'s paper2
 * container: `primary` (accentStrong) only measures 4.05:1 on paper2, under
 * the 4.5:1 AA floor for text, but 4.53:1 on paper. Square corners, no
 * elevation or shadow (the standard scrim does the separating), a single
 * 2dp ink rule above the actions, and `+` registration marks in the top
 * corners.
 *
 * [content] is an optional slot between the body and the actions, for a
 * [UnderlineTextField]. Actions are right-aligned [UnderlineButton]s:
 * [dismissLabel] muted with a dashed underline, [confirmLabel] solid ink or,
 * with [destructive], solid accent. A false [confirmEnabled] disables it.
 */
@Composable
fun ConfirmationDialog(
    title: String,
    dismissLabel: String,
    confirmLabel: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = colors.background,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box {
                Column {
                    // Scrolls when the window is short (large font scale,
                    // landscape, keyboard up) so the actions below stay pinned
                    // and reachable instead of being pushed off-screen.
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                    ) {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            color = colors.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (body != null) {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                        if (content != null) {
                            Box(modifier = Modifier.padding(top = 20.dp)) { content() }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(colors.onBackground),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UnderlineButton(
                            text = dismissLabel,
                            onClick = onDismissRequest,
                            style = UnderlineButtonStyle.Muted,
                        )
                        UnderlineButton(
                            text = confirmLabel,
                            onClick = onConfirm,
                            style = if (destructive) {
                                UnderlineButtonStyle.Destructive
                            } else {
                                UnderlineButtonStyle.Neutral
                            },
                            enabled = confirmEnabled,
                        )
                    }
                }

                RegistrationMark(modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                RegistrationMark(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
    }
}

/** Decorative `+` corner glyph; hidden from accessibility entirely. */
@Composable
private fun RegistrationMark(modifier: Modifier = Modifier) {
    Text(
        text = "+",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        modifier = modifier.clearAndSetSemantics {},
    )
}
