package com.fadhli.sonata.ui.sheets

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.HalftonePlaceholder
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono

/* The small pieces the five sheets share: rule, dashed divider, title, action row, bracket toggle, header. */

private val BracketStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

internal const val DIVIDER_ALPHA = 0.28f

/** The 48dp height of an action row and the minimum touch target of every control in a sheet. */
internal val SHEET_ROW_HEIGHT = 48.dp

/** The 2dp `onBackground` rule under a sheet's title or header. */
@Composable
internal fun SheetRule(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.onBackground),
    )
}

/** A 1dp dashed line (ink at 28%) drawn along the bottom edge of the content: the divider between rows. */
internal fun Modifier.dashedDividerBelow(color: Color, show: Boolean): Modifier = drawWithCache {
    val stroke = 1.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    onDrawWithContent {
        drawContent()
        if (show) {
            val y = size.height - stroke / 2
            drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, pathEffect = dash)
        }
    }
}

/** The sheet's title: titleLarge (Archivo Black), drawn uppercase, read by TalkBack as a natural-case heading. */
@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp)
            .semantics {
                heading()
                contentDescription = text
            },
    )
}

/**
 * One action row: a 24dp line icon, a 20dp gap and a titleMedium label, at least 48dp tall, with a dashed divider
 * under it when [showDivider]. The icon is decorative; the row is one merged TalkBack stop reading [label]
 * as a button. [tint] colours the label (accentStrong for a destructive row); [iconTint] the icon, [tint] by default.
 */
@Composable
internal fun SheetActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    iconTint: Color = tint,
    // A fuller TalkBack label than the visible one ("delete…" alone does not say what it deletes).
    description: String? = null,
    // False mutes the row (label and icon) and ignores taps, e.g. a rescan that is already running.
    enabled: Boolean = true,
) {
    val dividerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = DIVIDER_ALPHA)
    val mutedTint = MaterialTheme.colorScheme.onSurfaceVariant
    val labelTint = if (enabled) tint else mutedTint
    val glyphTint = if (enabled) iconTint else mutedTint
    Row(
        modifier = modifier
            .fillMaxWidth()
            .dashedDividerBelow(dividerColor, showDivider)
            .heightIn(min = SHEET_ROW_HEIGHT)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glyphTint,
            modifier = Modifier.size(24.dp),
        )
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = labelTint)
    }
}

/**
 * The `[×]` / `[ ]` text-glyph toggle. Purely visual: the row that holds it is the toggleable and carries the
 * checked state for TalkBack, so this glyph is hidden from accessibility (it would be read literally).
 */
@Composable
internal fun BracketToggle(checked: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = if (checked) "[×]" else "[ ]",
        style = BracketStyle,
        color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.clearAndSetSemantics {},
    )
}

/**
 * A tile printed twice, the back print offset and fainter (the playlist collage), [size] square. With no
 * [contentUri] both prints are the halftone placeholder.
 */
@Composable
internal fun StackedTile(contentUri: Uri?, shapeKey: Long, size: Dp, modifier: Modifier = Modifier) {
    val cell = cellSizeForTile(size)
    val offset = size / 10
    Box(modifier = modifier.size(size + offset)) {
        @Composable
        fun Print(printModifier: Modifier) {
            if (contentUri != null) {
                AlbumArt(
                    contentUri = contentUri,
                    shapeKey = shapeKey,
                    cellSize = cell,
                    contentDescription = null,
                    modifier = printModifier.size(size),
                )
            } else {
                HalftonePlaceholder(cellSize = cell, shapeKey = shapeKey, modifier = printModifier.size(size))
            }
        }
        Print(Modifier.offset(x = 0.dp, y = offset).alpha(0.45f))
        Print(Modifier.offset(x = offset, y = 0.dp))
    }
}

/**
 * The header of a track or playlist sheet: an [art] tile, a one-line [title] (titleMedium) and a [subtitle]
 * (bodyMedium, ink-soft), then the 2dp rule. The header is one merged TalkBack stop.
 */
@Composable
internal fun SheetHeader(
    title: String,
    subtitle: String,
    art: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            art()
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SheetRule()
    }
}
