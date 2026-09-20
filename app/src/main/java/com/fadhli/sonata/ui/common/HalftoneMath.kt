package com.fadhli.sonata.ui.common

import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * The pure math behind the halftone art tiles: grid layout, per-cell average
 * colour, luminance -> dot radius, cache key. Kept free of android.graphics so it is unit-tested
 * (HalftoneMathTest); the drawing that consumes it lives in
 * HalftoneTransformation.kt (Bitmap/Canvas) and HalftonePlaceholder.kt
 * (Compose DrawScope) and is verified on-device, not in unit tests.
 */

/**
 * Cell grid laid over a [widthPx] x [heightPx] bitmap. The output bitmap of
 * the halftone pass always has the input's size ([outputWidth]/[outputHeight]):
 * Coil sizes the decode to the request, and a transformation that resized it
 * would fight the layout's crop.
 *
 * @param cellPx cell edge in pixels (fractional allowed); must be >= 1
 */
internal class HalftoneGrid(val widthPx: Int, val heightPx: Int, val cellPx: Float) {
    init {
        require(cellPx >= 1f && widthPx > 0 && heightPx > 0) {
            "cellPx >= 1f, widthPx > 0, heightPx > 0 required"
        }
    }

    val columns: Int = ceil(widthPx / cellPx).toInt()
    val rows: Int = ceil(heightPx / cellPx).toInt()
    val outputWidth: Int get() = widthPx
    val outputHeight: Int get() = heightPx
}

/**
 * Rec.709 luminance of an sRGB `0xAARRGGBB` pixel, 0 (black)..1 (white).
 * Alpha is ignored: album art is opaque, and the halftone pass paints onto an
 * opaque paper color anyway.
 */
internal fun luminance(argb: Int): Float {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
}

/** [cellAverageColor] result for a cell with no pixels in the bitmap: transparent, so nothing is drawn. */
internal const val NO_CELL_COLOR = 0

/**
 * Mean colour of the pixels in grid cell ([column], [row]), averaged per sRGB
 * channel and returned opaque (source alpha is ignored, as in [luminance]).
 * This is the colour the cell's dot is drawn in. The cell rect is
 * `[column*cellPx, (column+1)*cellPx)` x `[row*cellPx, (row+1)*cellPx)` rounded
 * to pixels and clamped to the bitmap, so neighbouring cells share their
 * rounded edge (no gaps, no double counting) and edge cells are partial. A cell
 * wholly outside the bitmap has no pixels and reads as [NO_CELL_COLOR].
 *
 * @param pixels row-major, index = y * width + x
 */
internal fun cellAverageColor(
    pixels: IntArray,
    width: Int,
    height: Int,
    column: Int,
    row: Int,
    cellPx: Float,
): Int {
    val x0 = (column * cellPx).roundToInt().coerceIn(0, width)
    val x1 = ((column + 1) * cellPx).roundToInt().coerceIn(0, width)
    val y0 = (row * cellPx).roundToInt().coerceIn(0, height)
    val y1 = ((row + 1) * cellPx).roundToInt().coerceIn(0, height)
    if (x1 <= x0 || y1 <= y0) return NO_CELL_COLOR

    var red = 0L
    var green = 0L
    var blue = 0L
    for (y in y0 until y1) {
        val rowStart = y * width
        for (x in x0 until x1) {
            val argb = pixels[rowStart + x]
            red += (argb shr 16) and 0xFF
            green += (argb shr 8) and 0xFF
            blue += argb and 0xFF
        }
    }
    val count = ((x1 - x0) * (y1 - y0)).toLong()
    val r = (red.toFloat() / count).roundToInt()
    val g = (green.toFloat() / count).roundToInt()
    val b = (blue.toFloat() / count).roundToInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Dot radius for a cell of luminance [luminance] (clamped to 0..1): nearly
 * constant, with darkness only nudging the size. The dots carry the cover's
 * colour, so their size doesn't have to carry its tones; keeping them all close
 * to full size is what stops pale covers vanishing and dark ones reading as
 * mush (the ink build's wide 0..max range did both). Linear in darkness within
 * [[DOT_RADIUS_MIN_FRACTION], [DOT_RADIUS_MAX_FRACTION]] of the largest radius
 * that keeps neighbouring dots from overlapping (half a cell): white -> the
 * bottom of the band, black -> the top. Strictly decreasing in luminance,
 * linear in [cellPx].
 */
internal fun halftoneRadius(luminance: Float, cellPx: Float): Float {
    val darkness = 1f - luminance.coerceIn(0f, 1f)
    val fraction = DOT_RADIUS_MIN_FRACTION + (DOT_RADIUS_MAX_FRACTION - DOT_RADIUS_MIN_FRACTION) * darkness
    return cellPx * MAX_RADIUS_FRACTION * fraction
}

/** Largest dot radius as a fraction of the cell edge: dots touch, never overlap. */
private const val MAX_RADIUS_FRACTION = 0.5f

/** Dot radius for the palest cell, as a fraction of the largest radius. */
internal const val DOT_RADIUS_MIN_FRACTION = 0.80f

/** Dot radius for the darkest cell, as a fraction of the largest radius. */
internal const val DOT_RADIUS_MAX_FRACTION = 1.00f

/**
 * Part of the cache key, so a bitmap memory-cached under an older look is never
 * reused within a process (reinstall or Apply Changes keep the process alive).
 * Bump when the look changes with no other key input changing.
 * 1 = ink dots, luminance-sized, levels-stretched; 2 = colour dots, near-constant size;
 * 3 = the same, on a coarser grid (bigger, fewer dots).
 */
internal const val HALFTONE_STYLE_VERSION = 3

/**
 * A [cellPx] cell measured in destination (on-screen tile) pixels, expressed
 * in the bitmap's own pixels. Coil's thumbnail is not the tile's size (166px
 * for a 126px tile on the test device), and `ContentScale.Crop` rescales it by
 * `max(dstWidth/srcWidth, dstHeight/srcHeight)` when drawing, so a cell laid
 * out directly in bitmap pixels would show smaller (or larger) than the call
 * site asked for — and disagree with the placeholder, which is laid out in
 * true tile pixels. Never below one source pixel ([HalftoneGrid] requires it).
 */
internal fun cellSizeInSourcePx(cellPx: Float, srcWidth: Int, srcHeight: Int, dstWidth: Int, dstHeight: Int): Float {
    val scale = maxOf(dstWidth.toFloat() / srcWidth, dstHeight.toFloat() / srcHeight)
    return (cellPx / scale).coerceAtLeast(1f)
}

/** Constant dot radius for the no-art placeholder: ~1.5dp dots in a ~5.5dp cell. */
internal fun placeholderDotRadius(cellPx: Float): Float = cellPx * 0.27f

/**
 * Coil `Transformation.cacheKey`: Coil folds it into the request's memory
 * cache key, so a different cell size, paper colour or torn shape
 * ([shapeIndex], baked into the bitmap's transparent corners) can never be
 * served a bitmap halftoned with other parameters. The dot band and
 * [HALFTONE_STYLE_VERSION] are in it too: they change the output without
 * changing any call parameter.
 */
internal fun halftoneCacheKey(cellPx: Float, paperArgb: Int, shapeIndex: Int): String =
    "halftone-v$HALFTONE_STYLE_VERSION-cell=$cellPx-paper=${paperArgb.toUInt().toString(16)}-shape=$shapeIndex" +
        "-band=$DOT_RADIUS_MIN_FRACTION..$DOT_RADIUS_MAX_FRACTION"
