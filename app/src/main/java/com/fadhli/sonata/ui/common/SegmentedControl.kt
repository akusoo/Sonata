package com.fadhli.sonata.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataTheme

/** One cell of a [SegmentedControl]: what it shows and, when the visible text is not enough, what TalkBack reads. */
data class SegmentedOption<T>(val value: T, val label: String, val description: String? = null)

/**
 * The shared choice row (Theme, Minimum rating; identity 2026-11): square cells in a 1dp ink border, 1dp ink
 * dividers between cells, the selected cell filled with ink and its label in paper. Every cell is 48dp tall and at
 * least 48dp wide (it grows with the label and the font scale). One TalkBack group of radio buttons.
 *
 * The border and dividers are drawn lines on a plain rectangle: no clip, no rounded corners, no shadow.
 */
@Composable
fun <T> SegmentedControl(
    options: List<SegmentedOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onBackground
    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .sizeIn(minHeight = SEGMENT_HEIGHT)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawRect(
                    color = ink,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke),
                )
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selected
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = SEGMENT_HEIGHT, minHeight = SEGMENT_HEIGHT)
                    .then(if (isSelected) Modifier.drawBehind { drawRect(ink) } else Modifier)
                    .drawBehind {
                        // The divider between this cell and the next, drawn on the cell's right edge.
                        if (index < options.lastIndex) {
                            val stroke = 1.dp.toPx()
                            drawLine(ink, Offset(size.width - stroke / 2, 0f), Offset(size.width - stroke / 2, size.height), stroke)
                        }
                    }
                    .selectable(
                        selected = isSelected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = rememberPressStamp(),
                        role = Role.RadioButton,
                        onClick = { onSelect(option.value) },
                    )
                    .then(
                        if (option.description != null) {
                            Modifier.semantics { contentDescription = option.description }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) colors.background else ink,
                )
            }
        }
    }
}

/** Height (and minimum width) of a cell: the 48dp touch target. */
private val SEGMENT_HEIGHT = 48.dp

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SegmentedControlPreview() {
    SonataTheme {
        SegmentedControl(
            options = listOf("Light", "Dark", "System").map { SegmentedOption(it, it) },
            selected = "Light",
            onSelect = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
