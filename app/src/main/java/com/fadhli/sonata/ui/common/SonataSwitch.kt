package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The identity switch (2026-11): a square track with a 1.5dp ink outline; off = paper track with an ink thumb on
 * the left, on = ink-filled track with a paper thumb on the right. Square everywhere, drawn (no clip, no shadow).
 *
 * Purely visual, like the `[x]` glyph it replaces: the row that holds it is the toggleable and carries the state
 * for TalkBack, so the switch is hidden from accessibility. The 48dp touch target is that row's.
 */
@Composable
fun SonataSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    val paper = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clearAndSetSemantics {}
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                if (checked) drawRect(ink)
                drawRect(
                    color = ink,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke),
                )
                val inset = 5.dp.toPx()
                val thumb = size.height - 2 * inset
                val x = if (checked) size.width - inset - thumb else inset
                drawRect(color = if (checked) paper else ink, topLeft = Offset(x, inset), size = Size(thumb, thumb))
            },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SonataSwitchPreview() {
    SonataTheme {
        Box { SonataSwitch(checked = true) }
    }
}
