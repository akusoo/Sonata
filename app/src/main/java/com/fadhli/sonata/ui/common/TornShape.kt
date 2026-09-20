package com.fadhli.sonata.ui.common

import kotlin.math.hypot

/*
 * Pure data, assignment and geometry for the torn art-tile shapes — all
 * unit-tested (TornShapeTest). The android.graphics/Compose drawing that
 * consumes it lives in HalftoneTransformation.kt and HalftonePlaceholder.kt.
 */

/** Number of distinct torn shape variants. */
internal const val TORN_SHAPE_COUNT = 4

/**
 * Stable shape index for a track's [key] (its MediaStore id): the same track
 * always gets the same shape, and consecutive ids cycle through all shapes.
 * `floorMod`, not `%`, so a negative key still lands in `0 until count`.
 */
internal fun tornShapeIndex(key: Long, count: Int = TORN_SHAPE_COUNT): Int =
    Math.floorMod(key, count.toLong()).toInt()

/** How far a corner is pulled diagonally inward, as fractions of tile width ([dx]) and height ([dy]). */
internal data class CornerInset(val dx: Float, val dy: Float)

/** One torn-shape variant: an inset per corner. No rounding — the tile is a cut/torn quad. */
internal data class TornSpec(
    val topLeft: CornerInset,
    val topRight: CornerInset,
    val bottomRight: CornerInset,
    val bottomLeft: CornerInset,
)

/** Region of the source bitmap that is visible under `ContentScale.Crop`, in source pixels. */
internal data class CropRect(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Corner points of [spec]'s torn quad inside the rect at ([left], [top]) of
 * [width] x [height], as `[x0, y0, x1, y1, x2, y2, x3, y3]` clockwise (y down)
 * from the top-left. Each corner is pulled diagonally inward by its own
 * fractions of the rect's size.
 *
 * The shape is drawn as this polygon (a filled path in the placeholder, baked
 * into the bitmap by the Coil transformation) rather than applied with
 * `Modifier.clip`: a non-rectangular clip on every tile cost ~6x the frame
 * time when scrolling a Library list on the emulator (relative to baseline);
 * a filled path costs nothing measurable.
 */
internal fun tornPolygon(spec: TornSpec, left: Float, top: Float, width: Float, height: Float): FloatArray {
    val right = left + width
    val bottom = top + height
    return floatArrayOf(
        left + spec.topLeft.dx * width, top + spec.topLeft.dy * height,
        right - spec.topRight.dx * width, top + spec.topRight.dy * height,
        right - spec.bottomRight.dx * width, bottom - spec.bottomRight.dy * height,
        left + spec.bottomLeft.dx * width, bottom - spec.bottomLeft.dy * height,
    )
}

/**
 * The part of a [srcWidth] x [srcHeight] bitmap that `ContentScale.Crop`
 * leaves visible in a [dstWidth] x [dstHeight] box: the largest centered
 * region with the destination's aspect ratio, in source pixels. The torn
 * polygon has to be laid out on this region, not on the whole bitmap, or the
 * crop would slice its corners off for any non-square art.
 */
internal fun centerCropRect(srcWidth: Int, srcHeight: Int, dstWidth: Int, dstHeight: Int): CropRect {
    require(srcWidth > 0 && srcHeight > 0 && dstWidth > 0 && dstHeight > 0) {
        "all sizes must be > 0"
    }
    // Compare aspect ratios by cross-multiplying (Long: no rounding, no overflow).
    val destinationIsWider = dstWidth.toLong() * srcHeight > dstHeight.toLong() * srcWidth
    val visibleWidth: Float
    val visibleHeight: Float
    if (destinationIsWider) {
        visibleWidth = srcWidth.toFloat()
        visibleHeight = srcWidth.toFloat() * dstHeight / dstWidth
    } else {
        visibleHeight = srcHeight.toFloat()
        visibleWidth = srcHeight.toFloat() * dstWidth / dstHeight
    }
    return CropRect((srcWidth - visibleWidth) / 2f, (srcHeight - visibleHeight) / 2f, visibleWidth, visibleHeight)
}

/**
 * Whether ([x], [y]) lies inside the convex, clockwise-on-screen (y down)
 * [polygon] (`[x0, y0, x1, y1, ...]`, as [tornPolygon] returns), with at
 * least [margin] of clearance from every edge. The placeholder uses it to drop
 * dots that would poke out of a cut corner, since it can't clip them.
 */
internal fun isInsideConvexPolygon(x: Float, y: Float, polygon: FloatArray, margin: Float = 0f): Boolean {
    val points = polygon.size / 2
    for (i in 0 until points) {
        val j = (i + 1) % points
        val x1 = polygon[i * 2]
        val y1 = polygon[i * 2 + 1]
        val edgeX = polygon[j * 2] - x1
        val edgeY = polygon[j * 2 + 1] - y1
        val cross = edgeX * (y - y1) - edgeY * (x - x1)
        if (cross / hypot(edgeX, edgeY) < margin) return false
    }
    return true
}

/**
 * The [TORN_SHAPE_COUNT] variants. Insets stay within 0..0.06 ("a few
 * percent"), so a tile never loses more than a sliver of its art at any
 * corner. Each spec is a different irregular quad.
 */
internal val TornSpecs: List<TornSpec> = listOf(
    TornSpec(CornerInset(0.04f, 0.02f), CornerInset(0.01f, 0.05f), CornerInset(0.05f, 0.01f), CornerInset(0.02f, 0.04f)),
    TornSpec(CornerInset(0.01f, 0.05f), CornerInset(0.05f, 0.02f), CornerInset(0.02f, 0.04f), CornerInset(0.04f, 0.01f)),
    TornSpec(CornerInset(0.05f, 0.04f), CornerInset(0.00f, 0.02f), CornerInset(0.03f, 0.05f), CornerInset(0.00f, 0.01f)),
    TornSpec(CornerInset(0.00f, 0.02f), CornerInset(0.04f, 0.00f), CornerInset(0.01f, 0.02f), CornerInset(0.05f, 0.05f)),
)
