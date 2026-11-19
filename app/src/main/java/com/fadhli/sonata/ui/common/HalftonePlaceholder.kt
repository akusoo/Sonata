package com.fadhli.sonata.ui.common

import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/**
 * The one no-art placeholder for every art tile: constant-size ink dots
 * ([placeholderDotRadius], in a [cellSize] grid) on a paper tile with the torn
 * corners of [shapeKey]'s shape ([tornShapeIndex]). Replaces the four
 * per-screen music-note boxes that used to diverge in size, corner radius and
 * tint.
 *
 * Drawn from a cached bitmap. The placeholder sits under every tile — art
 * tiles included, since it stays visible until art resolves — and drawing its
 * ~170 dots as vector points on every frame was measurably slower than
 * baseline when scrolling a Library list on the emulator (median frame
 * 100-500ms vs 60-90ms on a loaded host; with the dots removed it matched
 * baseline — relative numbers, not absolutes). So each distinct
 * (size, cell, shape, colors) is rendered once into an [ImageBitmap] and
 * shared through [placeholderCache]; a frame is then one bitmap blit.
 *
 * The shape is the same [tornPolygon] the art bitmap uses (see
 * [HalftoneTransformation]), and [cellSize] is in the same tile pixels the
 * transformation's is, so a tile has the same outline and dot pitch with or
 * without art; dots that would poke out of a cut corner are simply not drawn.
 * Nothing is clipped — a per-tile path clip was the other big scroll cost on
 * the emulator.
 *
 * [dotColor] defaults to the theme's ink. It exists so a call site can carry a
 * state cue in the dots: the queue tints them with the accent for the current
 * track (the old queue placeholder tinted its music note the same way).
 *
 * Sized by [modifier], which must give it bounded constraints.
 */
@Composable
internal fun HalftonePlaceholder(
    cellSize: Dp,
    shapeKey: Long,
    modifier: Modifier = Modifier,
    dotColor: Color = Color.Unspecified,
) {
    val paper = LocalSonataExtraColors.current.paper2
    val dots = if (dotColor.isSpecified) dotColor else MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier.drawWithCache {
            val key = PlaceholderKey(
                widthPx = size.width.roundToInt().coerceAtLeast(1),
                heightPx = size.height.roundToInt().coerceAtLeast(1),
                cellPx = cellSize.toPx().coerceAtLeast(1f),
                shapeIndex = tornShapeIndex(shapeKey),
                paper = paper,
                dots = dots,
            )
            val bitmap = placeholderCache.get(key) ?: renderPlaceholder(key).also { placeholderCache.put(key, it) }
            onDrawBehind { drawImage(bitmap) }
        },
    )
}

private data class PlaceholderKey(
    val widthPx: Int,
    val heightPx: Int,
    val cellPx: Float,
    val shapeIndex: Int,
    val paper: Color,
    val dots: Color,
)

/**
 * Rendered placeholders by [PlaceholderKey], bounded by bytes rather than
 * count: a small tile's bitmap is a few tens of KB but Now Playing's 240dp
 * tile is ~1.6MB (more at higher densities). A screen shows a handful of
 * distinct ones (tile size x 4 shapes x 2 dot colors at most), which 8MB holds.
 * Rendered on first draw of each key (a few ms at most), on the main thread.
 */
private const val PLACEHOLDER_CACHE_BYTES = 8 * 1024 * 1024

private val placeholderCache = object : LruCache<PlaceholderKey, ImageBitmap>(PLACEHOLDER_CACHE_BYTES) {
    override fun sizeOf(key: PlaceholderKey, value: ImageBitmap): Int = value.width * value.height * 4
}

private fun renderPlaceholder(key: PlaceholderKey): ImageBitmap {
    val width = key.widthPx.toFloat()
    val height = key.heightPx.toFloat()
    val grid = HalftoneGrid(key.widthPx, key.heightPx, key.cellPx)
    val polygon = tornPolygon(TornSpecs[key.shapeIndex], 0f, 0f, width, height)
    val shape = Path().apply {
        moveTo(polygon[0], polygon[1])
        for (i in 2 until polygon.size step 2) lineTo(polygon[i], polygon[i + 1])
        close()
    }
    val radius = placeholderDotRadius(key.cellPx)
    val centers = buildList(grid.rows * grid.columns) {
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                val x = (column + 0.5f) * key.cellPx
                val y = (row + 0.5f) * key.cellPx
                if (isInsideConvexPolygon(x, y, polygon, margin = radius)) add(Offset(x, y))
            }
        }
    }

    val image = ImageBitmap(key.widthPx, key.heightPx)
    // Everything is in pixels already, so the draw scope's density is irrelevant.
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width, height)) {
        drawPath(shape, key.paper)
        drawPoints(centers, PointMode.Points, key.dots, strokeWidth = radius * 2f, cap = StrokeCap.Round)
    }
    return image
}
