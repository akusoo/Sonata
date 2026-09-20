package com.fadhli.sonata.ui.common

import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The pure math behind the halftone art tiles: grid layout, luminance -> dot
 * radius, cache key. Kept free of android.graphics so it is unit-tested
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

/**
 * Mean [luminance] of the pixels in grid cell ([column], [row]). The cell
 * rect is `[column*cellPx, (column+1)*cellPx)` x `[row*cellPx, (row+1)*cellPx)`
 * rounded to pixels and clamped to the bitmap, so neighbouring cells share
 * their rounded edge (no gaps, no double counting) and edge cells are partial.
 * A cell wholly outside the bitmap has no pixels and reads as white (1f):
 * nothing to ink.
 *
 * @param pixels row-major, index = y * width + x
 */
internal fun cellLuminance(
    pixels: IntArray,
    width: Int,
    height: Int,
    column: Int,
    row: Int,
    cellPx: Float,
): Float {
    val x0 = (column * cellPx).roundToInt().coerceIn(0, width)
    val x1 = ((column + 1) * cellPx).roundToInt().coerceIn(0, width)
    val y0 = (row * cellPx).roundToInt().coerceIn(0, height)
    val y1 = ((row + 1) * cellPx).roundToInt().coerceIn(0, height)
    if (x1 <= x0 || y1 <= y0) return 1f

    var sum = 0f
    for (y in y0 until y1) {
        val rowStart = y * width
        for (x in x0 until x1) sum += luminance(pixels[rowStart + x])
    }
    return sum / ((x1 - x0) * (y1 - y0))
}

/**
 * Dot radius for a cell of luminance [luminance] (clamped to 0..1). Dot *area*
 * tracks darkness (the way print halftones do), so radius goes with
 * sqrt(darkness): white -> 0, black -> half a cell, at which neighbouring dots
 * are just tangent. Capped there on purpose: the textbook full-coverage
 * radius (cell * sqrt(2)/2) fused dark covers into solid black slabs on
 * device, and a tile of ink squares is worse than the plain art it replaces.
 * Strictly decreasing in luminance, linear in [cellPx].
 */
internal fun halftoneRadius(luminance: Float, cellPx: Float): Float {
    val darkness = 1f - luminance.coerceIn(0f, 1f)
    return cellPx * MAX_RADIUS_FRACTION * sqrt(darkness)
}

/** Largest dot radius as a fraction of the cell edge: dots touch, never overlap. */
private const val MAX_RADIUS_FRACTION = 0.5f

/**
 * Per-image levels for the cell luminances: stretches them so the 2nd
 * percentile maps to 0 and the 98th to 1 (clamped), keeping their order. Most
 * cover art sits in a narrow band (a dark cover is all 0.05-0.3), which
 * without this comes out as one uniform blob of near-max dots; stretching
 * spreads the tones across the whole dot range so the image reads. Percentiles
 * rather than min/max so a lone highlight or speck doesn't compress the rest.
 * A near-flat image (range under [MIN_STRETCH_RANGE]) is returned unchanged:
 * there's no contrast to find, and stretching would only amplify noise.
 * Returns a new array; [luminances] is not modified.
 */
internal fun stretchLuminances(luminances: FloatArray): FloatArray {
    if (luminances.isEmpty()) return FloatArray(0)
    val sorted = luminances.sortedArray()
    val low = sorted[((sorted.size - 1) * STRETCH_LOW_PERCENTILE).roundToInt()]
    val high = sorted[((sorted.size - 1) * STRETCH_HIGH_PERCENTILE).roundToInt()]
    val span = high - low
    if (span < MIN_STRETCH_RANGE) return luminances.copyOf()
    return FloatArray(luminances.size) { ((luminances[it] - low) / span).coerceIn(0f, 1f) }
}

private const val STRETCH_LOW_PERCENTILE = 0.02f
private const val STRETCH_HIGH_PERCENTILE = 0.98f
private const val MIN_STRETCH_RANGE = 0.05f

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
 * cache key, so a different cell size, palette or torn shape ([shapeIndex],
 * baked into the bitmap's transparent corners) can never be served a bitmap
 * halftoned with other parameters.
 */
internal fun halftoneCacheKey(cellPx: Float, inkArgb: Int, paperArgb: Int, shapeIndex: Int): String =
    "halftone-cell=$cellPx-ink=${inkArgb.toUInt().toString(16)}-paper=${paperArgb.toUInt().toString(16)}-shape=$shapeIndex"
