package com.fadhli.sonata.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A dashed divider is drawn between rows and never after the last one.
 * False for an out-of-range [index] and for an empty list.
 */
internal fun showsDividerAfter(index: Int, itemCount: Int): Boolean =
    index in 0 until itemCount - 1

/**
 * A Concept C "ledger row": an optional [leading] slot, a [title] with an
 * optional [secondary] line, an optional [trailing] slot, and a full-bleed
 * dashed divider (1dp, ink at 28%) under it when [showDivider] is true (see
 * [showsDividerAfter]).
 *
 * The row has no horizontal padding of its own outside its content: the
 * [contentPadding] sits inside the clickable area, so the divider and the
 * press stamp (see [PressStampIndication]) bleed edge to edge. Generic on
 * purpose (strings and slots, no track types): the album, artist and
 * playlist rows reuse it.
 *
 * [onClick] null makes the row static (no click, no stamp). Pressing otherwise flashes the paper-2 stamp instead of a ripple. [stampAnimated]
 * false (system animations off) applies and removes it with no fade.
 */
@Composable
fun LedgerRow(
    title: String,
    onClick: (() -> Unit)?,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    secondary: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    secondaryStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    contentPadding: PaddingValues = PaddingValues(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
    stampAnimated: Boolean = rememberAnimationsEnabled(),
    /** A custom second line in place of [secondary] (the Folders rows: a start-ellipsized path and a count). */
    secondaryContent: (@Composable () -> Unit)? = null,
    /** Drawn right of the title on the same line (the live equalizer on the playing song row). Decorative. */
    titleSuffix: (@Composable () -> Unit)? = null,
    /** TalkBack's full label in place of the merged visible text (i49-b: "Volume normalization, track"). */
    description: String? = null,
    /** TalkBack's hint for a tappable row ("double tap to <onClickLabel>"). Only read when [onClick] is set. */
    onClickLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val dividerColor = colors.onBackground.copy(alpha = DIVIDER_ALPHA)
    val stamp = rememberPressStamp(animated = stampAnimated)
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Drawn after the content so the divider stays visible over the press stamp.
            .drawWithCache {
                val stroke = 1.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                onDrawWithContent {
                    drawContent()
                    if (showDivider) {
                        val y = size.height - stroke / 2
                        drawLine(
                            color = dividerColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            pathEffect = dash,
                        )
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // No click (and so no press stamp) when [onClick] is null: an edit-mode row is not tappable.
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = stamp,
                            onClickLabel = onClickLabel,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f)) {
                if (titleSuffix == null) {
                    Text(
                        text = title,
                        style = titleStyle,
                        color = colors.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = titleStyle,
                            color = colors.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        titleSuffix()
                    }
                }
                if (secondaryContent != null) {
                    secondaryContent()
                } else if (secondary != null) {
                    Text(
                        text = secondary,
                        style = secondaryStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke(this)
        }
    }
}

/** The M-09 press stamp in paper-2, for any tappable that should flash instead of rippling. */
@Composable
internal fun rememberPressStamp(animated: Boolean = rememberAnimationsEnabled()): PressStampIndication {
    val color = MaterialTheme.colorScheme.surfaceVariant
    return remember(animated, color) { PressStampIndication(color = color, animated = animated) }
}

private const val DIVIDER_ALPHA = 0.28f
private const val STAMP_IN_MS = 80
private const val STAMP_OUT_MS = 120

/**
 * M-09, the press stamp: no ripple; a full-bleed [color] (paper-2) flashes
 * behind the row on press, 80ms in (linear) and 120ms out (LinearOutSlowIn).
 * With [animated] false there is no fade: the stamp appears on press and
 * disappears on release. (The motion table gives M-09 no reduced-motion
 * fallback of its own; "no fade" is the reading used here.)
 */
internal class PressStampIndication(
    private val color: Color,
    private val animated: Boolean,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressStampNode(interactionSource, color, animated)

    override fun equals(other: Any?): Boolean =
        other is PressStampIndication && other.color == color && other.animated == animated

    override fun hashCode(): Int = 31 * color.hashCode() + animated.hashCode()
}

private class PressStampNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val animated: Boolean,
) : Modifier.Node(), DrawModifierNode {

    // 0 = hidden, 1 = full stamp. Read in draw(), so changes redraw without recomposing.
    private val progress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var pressJob: Job? = null
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressJob = launch {
                        if (animated) {
                            progress.animateTo(1f, tween(STAMP_IN_MS, easing = LinearEasing))
                        } else {
                            progress.snapTo(1f)
                        }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val pressed = pressJob
                        launch {
                            // A quick tap emits Press and Release back to back; let the stamp finish
                            // coming in first, or the release would cancel it before a single frame.
                            pressed?.join()
                            if (animated) {
                                progress.animateTo(0f, tween(STAMP_OUT_MS, easing = LinearOutSlowInEasing))
                            } else {
                                progress.snapTo(0f)
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        // Behind the row's content, so text and art stay on top of the stamp.
        drawRect(color = color, alpha = progress.value)
        drawContent()
    }
}
