package com.fadhli.sonata.ui.common

import androidx.compose.ui.geometry.Offset

/**
 * Polyline of a gentle irregular wave for the top edge of a bar (y down).
 *
 * Returns a list of points representing the torn/wavy top edge:
 * - First point at x = 0
 * - Last point at x = widthPx
 * - X is monotonically non-decreasing
 * - All y values within 0..amplitudePx (peaks at y=0, valleys near amplitudePx)
 * - Fully deterministic (fixed pattern, no randomness)
 * - Irregular period of roughly 40 to 55 dp-equivalent, so point count grows with width
 *
 * @param widthPx the horizontal extent of the edge in pixels; must be positive
 * @param amplitudePx the vertical swing of the wave (peak to valley) in pixels; must be non-negative
 * @return a list of points forming the wavy polyline
 * @throws IllegalArgumentException if widthPx <= 0 or amplitudePx < 0
 */
internal fun tornEdgePoints(widthPx: Float, amplitudePx: Float): List<Offset> {
    TODO("not implemented")
}
