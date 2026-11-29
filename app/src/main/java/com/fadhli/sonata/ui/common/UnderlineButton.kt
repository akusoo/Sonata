package com.fadhli.sonata.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class UnderlineButtonStyle {
    /** Dismiss/cancel: muted ink, dashed underline. */
    Muted,

    /** A secondary action in full ink with a dashed underline (identity 2026-11 text link: Close, Rescan library). */
    Link,

    /** Confirm with no downside (Create/Rename/Save): ink, solid underline. */
    Neutral,

    /** Confirm that destroys something: accent, solid underline. */
    Destructive,

    /**
     * A control whose "on" state is showing (the pinned playlists' `unpin`):
     * strong accent text, solid underline. Looks like [Destructive] but is a
     * different meaning, so it has its own name.
     */
    Active,
}

/**
 * Text-only button whose only chrome is an underline — Concept C's action
 * device. Disabled drops the underline and mutes the text, so "can't tap
 * this" reads without relying on color alone.
 *
 * The visible target is just the text, but the touch target is at least
 * 48dp in both dimensions (same expand-with-`sizeIn` approach as the queue
 * drag handle).
 */
@Composable
fun UnderlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: UnderlineButtonStyle = UnderlineButtonStyle.Neutral,
    enabled: Boolean = true,
    // A fuller TalkBack label than the visible text ("clear" alone is ambiguous). The visible text
    // is hidden from semantics when this is set, so it is not read twice.
    contentDescription: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    // `primary` is the accent-strong tone: the contrast-safe accent, used here as
    // real text color (a warning for Destructive, an "on" state for Active)
    // rather than decoration.
    val color = if (!enabled) {
        muted
    } else {
        when (style) {
            UnderlineButtonStyle.Muted -> muted
            UnderlineButtonStyle.Neutral, UnderlineButtonStyle.Link -> colors.onBackground
            UnderlineButtonStyle.Destructive, UnderlineButtonStyle.Active -> colors.primary
        }
    }
    val underline = enabled

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            modifier = Modifier
                .then(if (contentDescription != null) Modifier.clearAndSetSemantics {} else Modifier)
                .drawBehind {
                    if (underline) {
                        val stroke = 2.dp.toPx()
                        val y = size.height - stroke / 2
                        drawLine(
                            color = color,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            pathEffect = if (style == UnderlineButtonStyle.Muted || style == UnderlineButtonStyle.Link) {
                                PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                            } else {
                                null
                            },
                        )
                    }
                }
                .padding(bottom = 4.dp),
        )
    }
}
