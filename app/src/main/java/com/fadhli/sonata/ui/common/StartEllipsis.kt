package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

private const val ELLIPSIS = "…"

/**
 * The longest tail of [text] that [fits] once a leading ellipsis is put in front of it, with the ellipsis
 * (`…tail`). Text that fits as it is comes back unchanged. When not even the bare ellipsis fits, it comes back
 * alone. [fits] must be monotonic: if a tail fits, every shorter tail fits too (true for measured widths), so
 * the tail length is found by binary search.
 */
internal fun startEllipsize(text: String, fits: (String) -> Boolean): String {
    if (fits(text)) return text
    if (!fits(ELLIPSIS)) return ELLIPSIS
    var low = 0
    var high = text.length - 1
    var best = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (fits(ELLIPSIS + text.takeLast(mid))) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return ELLIPSIS + text.takeLast(best)
}

/**
 * One line of [text] that ends where the text ends: when it is too wide for the space it is given, the start
 * is replaced by an ellipsis (see [startEllipsize]). Compose's own ellipsis only cuts the end, and a folder's
 * path is only readable from its end. The width is measured here, after layout, so it is exact for the font
 * scale in effect.
 */
@Composable
internal fun StartEllipsisText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val shown = remember(text, style, maxWidthPx) {
            startEllipsize(text) { candidate ->
                measurer.measure(candidate, style, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                    .size.width <= maxWidthPx
            }
        }
        Text(
            text = shown,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}
