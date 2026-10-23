package com.fadhli.sonata.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path

/*
 * The gentle irregular wave along the top edge of the mini-player bar. The
 * 3c-3 bottom sheet frame reuses the same polygon, inverted.
 *
 * Draw it as ONE filled path (tornBarPath) via drawWithCache / drawBehind,
 * never with Modifier.clip: a non-rectangular clip on torn shapes cost ~6x
 * frame time on lists (see TornShape.kt).
 */

// Half-period lengths as fractions of basePeriodPx / 2, peak-to-valley and valley-to-peak alternately.
// Seven entries against the peak/valley alternation and the four-entry depth tables below, so the
// wave takes many half-periods to repeat and reads as irregular rather than a fixed sawtooth.
private val HALF_PERIOD_FACTORS = floatArrayOf(0.85f, 1.1f, 0.95f, 1.15f, 0.9f, 1.05f, 1.0f)

// How far each valley drops, and each peak sits below the top, as fractions of the amplitude.
private val VALLEY_DEPTHS = floatArrayOf(1f, 0.85f, 0.95f, 0.9f)
private val PEAK_LIFTS = floatArrayOf(0f, 0.1f, 0.04f, 0.12f)

/**
 * Polyline of the torn top edge of a bar of [widthPx], y down: it starts on a
 * peak at x = 0, swings between peaks near y = 0 and valleys near
 * [amplitudePx], and ends at x = [widthPx]. Half-periods and depths follow
 * fixed tables, so the edge is irregular but identical on every call (no
 * shimmer between recompositions). [basePeriodPx] is the mean peak-to-peak
 * distance in PIXELS (not dp); callers pass the design's ~48dp converted with the
 * current density, the default only suits tests and previews at 1x.
 */
internal fun tornEdgePoints(
    widthPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float = 48f,
): List<Offset> {
    require(widthPx > 0f) { "widthPx must be positive, got $widthPx" }
    require(amplitudePx >= 0f) { "amplitudePx must not be negative, got $amplitudePx" }
    // A floor of 1px also keeps x advancing, so the loop below always ends.
    require(basePeriodPx >= 1f) { "basePeriodPx must be at least 1px, got $basePeriodPx" }

    val points = mutableListOf(Offset(0f, 0f))
    var x = 0f
    var step = 0
    while (true) {
        x += basePeriodPx / 2f * HALF_PERIOD_FACTORS[step % HALF_PERIOD_FACTORS.size]
        val isValley = step % 2 == 0
        val y = amplitudePx * if (isValley) {
            VALLEY_DEPTHS[(step / 2) % VALLEY_DEPTHS.size]
        } else {
            PEAK_LIFTS[(step / 2) % PEAK_LIFTS.size]
        }
        if (x >= widthPx) {
            // Finish on the segment that crosses the right edge, cut at widthPx.
            val previous = points.last()
            val t = (widthPx - previous.x) / (x - previous.x)
            points += Offset(widthPx, previous.y + (y - previous.y) * t)
            return points
        }
        points += Offset(x, y)
        step++
    }
}

/**
 * The filled outline of a bar [widthPx] x [heightPx] whose top edge is the
 * wave from [tornEdgePoints]. One closed path, so it costs a single fill.
 */
internal fun tornBarPath(
    widthPx: Float,
    heightPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float,
): Path {
    val edge = tornEdgePoints(widthPx, amplitudePx, basePeriodPx)
    return Path().apply {
        moveTo(edge.first().x, edge.first().y)
        for (i in 1 until edge.size) lineTo(edge[i].x, edge[i].y)
        lineTo(widthPx, heightPx)
        lineTo(0f, heightPx)
        close()
    }
}

/** Steps in one full repeat of the wave: lcm(7 half-period factors, 8 = 2 parities x 4 depth entries). */
private const val CYCLE_STEPS = 56

/**
 * Length in pixels after which the wave repeats exactly: 56 half-periods (see [CYCLE_STEPS]). A scroll offset
 * is taken modulo this, so a wave scrolled by a full cycle is the same wave.
 */
internal fun tornEdgeCycleLength(basePeriodPx: Float): Float {
    var factorSum = 0f
    for (step in 0 until CYCLE_STEPS) factorSum += HALF_PERIOD_FACTORS[step % HALF_PERIOD_FACTORS.size]
    return basePeriodPx / 2f * factorSum
}

/** y of the wave's node for [step] (any step; the tables repeat every [CYCLE_STEPS]). */
private fun nodeY(step: Int, amplitudePx: Float): Float {
    val s = step % CYCLE_STEPS
    val depth = if (s % 2 == 0) {
        VALLEY_DEPTHS[(s / 2) % VALLEY_DEPTHS.size]
    } else {
        PEAK_LIFTS[(s / 2) % PEAK_LIFTS.size]
    }
    return amplitudePx * depth
}

/**
 * The same irregular wave as [tornEdgePoints], but as a continuous, endlessly repeating pattern viewed through
 * a window [widthPx] wide that starts [offsetPx] into it. Increasing [offsetPx] slides the pattern left;
 * decreasing it slides it right; any offset (negative or past one cycle, see [tornEdgeCycleLength]) is valid.
 * The polyline runs from x = 0 to x = [widthPx], y in `0..amplitudePx`, and a small change of offset moves it
 * smoothly (nothing pops), so animating the offset scrolls the same texture across the bar.
 */
internal fun scrolledTornEdgePoints(
    widthPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float,
    offsetPx: Float,
): List<Offset> {
    require(widthPx > 0f) { "widthPx must be positive, got $widthPx" }
    require(amplitudePx >= 0f) { "amplitudePx must not be negative, got $amplitudePx" }
    require(basePeriodPx >= 1f) { "basePeriodPx must be at least 1px, got $basePeriodPx" }

    val cycle = tornEdgeCycleLength(basePeriodPx)
    val offset = ((offsetPx % cycle) + cycle) % cycle
    val end = offset + widthPx
    val points = mutableListOf<Offset>()
    // The wave is a repeating chain of nodes; the node at x = 0 carries the last step's height, so the chain
    // joins itself at every cycle boundary.
    var previousX = 0f
    var previousY = nodeY(CYCLE_STEPS - 1, amplitudePx)
    var step = 0
    var started = false
    while (true) {
        val x = previousX + basePeriodPx / 2f * HALF_PERIOD_FACTORS[step % HALF_PERIOD_FACTORS.size]
        val y = nodeY(step, amplitudePx)
        if (!started && x > offset) {
            // The segment (previous, this) holds the window's left edge: start on it.
            val t = (offset - previousX) / (x - previousX)
            points += Offset(0f, previousY + (y - previousY) * t)
            started = true
        }
        if (started) {
            if (x >= end) {
                val t = (end - previousX) / (x - previousX)
                points += Offset(widthPx, previousY + (y - previousY) * t)
                return points
            }
            points += Offset(x - offset, y)
        }
        previousX = x
        previousY = y
        step++
    }
}

/**
 * One cubic Bezier piece of a smooth edge. It starts where the previous piece ends (or at [SmoothEdge.start]),
 * and [end] is the node it reaches; [control1] leaves the start, [control2] arrives at [end].
 */
internal data class EdgeCubic(val control1: Offset, val control2: Offset, val end: Offset)

/** A smooth edge: [start], then cubic pieces joined end to start. */
internal data class SmoothEdge(val start: Offset, val segments: List<EdgeCubic>)

/**
 * The same window and nodes as [scrolledTornEdgePoints], joined by cubic pieces with horizontal tangents at
 * every node (each piece's controls sit at the middle x of its chord, at the end heights), so crests and
 * troughs read as rounded waves instead of sharp teeth. Horizontal tangents make neighbouring pieces meet
 * without a kink, and because every piece is monotone in y between its two node heights the curve never
 * leaves `0..amplitudePx`. It passes through exactly the points [scrolledTornEdgePoints] returns (same count
 * and order), so it is continuous across scroll steps and the cycle wrap like the polyline.
 */
internal fun scrolledSmoothTornEdge(
    widthPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float,
    offsetPx: Float,
): SmoothEdge {
    val points = scrolledTornEdgePoints(widthPx, amplitudePx, basePeriodPx, offsetPx)
    return SmoothEdge(
        start = points.first(),
        segments = points.zipWithNext { a, b ->
            val midX = (a.x + b.x) / 2f
            EdgeCubic(Offset(midX, a.y), Offset(midX, b.y), b)
        },
    )
}

/**
 * [scrolledTornBarPath] with the rounded edge of [scrolledSmoothTornEdge]: one closed path, the bar body under
 * the moving wave. Used by the mini player only; the bottom sheets keep [tornBarPath]'s zigzag.
 */
internal fun scrolledSmoothTornBarPath(
    widthPx: Float,
    heightPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float,
    offsetPx: Float,
): Path {
    val edge = scrolledSmoothTornEdge(widthPx, amplitudePx, basePeriodPx, offsetPx)
    return Path().apply {
        moveTo(edge.start.x, edge.start.y)
        for (seg in edge.segments) {
            cubicTo(seg.control1.x, seg.control1.y, seg.control2.x, seg.control2.y, seg.end.x, seg.end.y)
        }
        lineTo(widthPx, heightPx)
        lineTo(0f, heightPx)
        close()
    }
}

/** [tornBarPath] for the scrolled wave: one closed path, the bar body under the moving edge. */
internal fun scrolledTornBarPath(
    widthPx: Float,
    heightPx: Float,
    amplitudePx: Float,
    basePeriodPx: Float,
    offsetPx: Float,
): Path {
    val edge = scrolledTornEdgePoints(widthPx, amplitudePx, basePeriodPx, offsetPx)
    return Path().apply {
        moveTo(edge.first().x, edge.first().y)
        for (i in 1 until edge.size) lineTo(edge[i].x, edge[i].y)
        lineTo(widthPx, heightPx)
        lineTo(0f, heightPx)
        close()
    }
}
