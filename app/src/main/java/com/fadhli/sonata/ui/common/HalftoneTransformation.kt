package com.fadhli.sonata.ui.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.annotation.ColorInt
import coil3.size.Dimension
import coil3.size.Size
import coil3.transform.Transformation

/**
 * Coil [Transformation] that turns album art into an ink-on-paper halftone
 * tile with torn corners: the bitmap is divided into a [cellPx] grid, each
 * cell's mean luminance (levels-stretched per image, see [stretchLuminances])
 * sets the radius of one [inkArgb] dot (darker = bigger, see [halftoneRadius])
 * on [paperArgb], and the tile's corners are cut to the [shapeIndex]th
 * [TornSpecs] polygon, laid out on the part of the bitmap that
 * `ContentScale.Crop` will actually show.
 *
 * The shape is baked into the pixels (transparent corners) instead of applied
 * with `Modifier.clip` at draw time: a path clip on every tile made a Library
 * list scroll ~6x slower per frame on the emulator (relative to baseline).
 * Baking it in costs nothing per frame. Paper is painted as an antialiased polygon first; the dots are then
 * drawn `SRC_ATOP`, which keeps them off any pixel the polygon didn't cover.
 *
 * [cellPx] is in the tile's on-screen pixels, like the placeholder's; the
 * transformation converts it to the (differently sized) bitmap's pixels with
 * [cellSizeInSourcePx], so a tile has the same dot pitch with or without art.
 *
 * Runs once per decode inside Coil's fetch/decode pipeline (on a worker
 * thread; ~1ms median on the emulator) and the result goes into Coil's memory cache
 * under [cacheKey], which includes every parameter — so scrolling a list
 * re-uses the halftoned bitmap rather than recomputing it, and it is not a
 * real-time filter.
 *
 * The output is the same size as [input] (see [HalftoneGrid]); Coil has
 * already sized the decode to the target.
 *
 * All the numbers come from the unit-tested functions in `HalftoneMath.kt` /
 * `TornShape.kt`; what is left here is `android.graphics` plumbing, verified
 * on-device rather than in unit tests (no Robolectric in this project).
 */
internal class HalftoneTransformation(
    private val cellPx: Float,
    @param:ColorInt private val inkArgb: Int,
    @param:ColorInt private val paperArgb: Int,
    private val shapeIndex: Int,
) : Transformation() {

    override val cacheKey: String = halftoneCacheKey(cellPx, inkArgb, paperArgb, shapeIndex)

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        val destinationWidth = (size.width as? Dimension.Pixels)?.px ?: width
        val destinationHeight = (size.height as? Dimension.Pixels)?.px ?: height

        // The call site's cell is in on-screen tile pixels; the bitmap is usually a different size.
        val sourceCellPx = cellSizeInSourcePx(cellPx, width, height, destinationWidth, destinationHeight)
        val grid = HalftoneGrid(width, height, sourceCellPx)

        // One bulk read; Coil hands transformations a software bitmap (it converts hardware ones).
        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)

        // The tile's shape lives on the visible (center-cropped) part of the bitmap.
        val crop = centerCropRect(width, height, destinationWidth, destinationHeight)
        val polygon = tornPolygon(TornSpecs[shapeIndex], crop.left, crop.top, crop.width, crop.height)
        val shape = Path().apply {
            moveTo(polygon[0], polygon[1])
            for (i in 2 until polygon.size step 2) lineTo(polygon[i], polygon[i + 1])
            close()
        }

        val output = Bitmap.createBitmap(grid.outputWidth, grid.outputHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawPath(
            shape,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = paperArgb
                style = Paint.Style.FILL
            },
        )

        // Two passes: the levels stretch needs every cell's luminance before any dot's radius is known.
        val luminances = FloatArray(grid.rows * grid.columns)
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                luminances[row * grid.columns + column] =
                    cellLuminance(pixels, width, height, column, row, sourceCellPx)
            }
        }
        val stretched = stretchLuminances(luminances)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                val radius = halftoneRadius(stretched[row * grid.columns + column], sourceCellPx)
                if (radius < MIN_VISIBLE_RADIUS_PX) continue
                canvas.drawCircle((column + 0.5f) * sourceCellPx, (row + 0.5f) * sourceCellPx, radius, dotPaint)
            }
        }
        return output
    }

    private companion object {
        /** Dots thinner than this render as sub-pixel noise; skip them and let the paper show. */
        const val MIN_VISIBLE_RADIUS_PX = 0.3f
    }
}
