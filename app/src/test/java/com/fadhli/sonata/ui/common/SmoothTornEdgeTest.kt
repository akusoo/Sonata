package com.fadhli.sonata.ui.common

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Test

/**
 * Pure tests for the smooth (cubic Bezier) scrolling torn edge of the mini player (3c-13 item 2).
 *
 * The smooth edge must pass through the same nodes as [scrolledTornEdgePoints], in the same order, but join
 * them with curves so the crests and troughs are rounded. The polyline-as-straight-cubics stub fails the
 * "bends" and "tangents" tests (they only hold for real curves); the rest guard the contract every version
 * must keep (endpoints, node set, y range, seamless scrolling and cycle wrap).
 */
class SmoothScrolledTornEdgeTest {

    private val width = 390f
    private val amplitude = 8.4f
    private val period = 67.2f
    private val tol = 0.01f
    private val cycle = tornEdgeCycleLength(period)

    private fun edge(offset: Float): SmoothEdge = scrolledSmoothTornEdge(width, amplitude, period, offset)

    private fun polyline(offset: Float): List<Offset> = scrolledTornEdgePoints(width, amplitude, period, offset)

    private fun length(v: Offset): Float = sqrt(v.x * v.x + v.y * v.y)

    private fun cross(a: Offset, b: Offset): Float = a.x * b.y - a.y * b.x

    private fun dot(a: Offset, b: Offset): Float = a.x * b.x + a.y * b.y

    /** Point on one cubic piece starting at [from], at parameter [t] in 0..1. */
    private fun cubicPoint(from: Offset, seg: EdgeCubic, t: Float): Offset {
        val u = 1f - t
        val a = u * u * u
        val b = 3f * u * u * t
        val c = 3f * u * t * t
        val d = t * t * t
        return Offset(
            a * from.x + b * seg.control1.x + c * seg.control2.x + d * seg.end.x,
            a * from.y + b * seg.control1.y + c * seg.control2.y + d * seg.end.y,
        )
    }

    /** The whole curve as dense points: [perSegment] samples per cubic piece, plus the start. */
    private fun sampled(e: SmoothEdge, perSegment: Int = 32): List<Offset> {
        val out = mutableListOf(e.start)
        var from = e.start
        for (seg in e.segments) {
            for (i in 1..perSegment) out += cubicPoint(from, seg, i.toFloat() / perSegment)
            from = seg.end
        }
        return out
    }

    /** y of the sampled curve at [x] by linear interpolation between neighbouring samples. */
    private fun yAt(samples: List<Offset>, x: Float): Float {
        val i = samples.indexOfLast { it.x <= x }.coerceIn(0, samples.size - 2)
        val a = samples[i]
        val b = samples[i + 1]
        if (b.x == a.x) return a.y
        return a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
    }

    // ---- endpoints and nodes

    @Test
    fun `the edge starts at x=0 and ends at x=width`() {
        for (offset in listOf(0f, 13.7f, 500f, 1500f)) {
            val e = edge(offset)
            assertThat(e.start.x).isWithin(tol).of(0f)
            assertThat(e.segments.last().end.x).isWithin(tol).of(width)
        }
    }

    @Test
    fun `the edge touches the same points as the polyline, in order`() {
        // Same window, same nodes, same count: the ends meet the bar's sides exactly as the polyline does.
        for (offset in listOf(0f, 13.7f, 500f, 1500f)) {
            val e = edge(offset)
            val touched = listOf(e.start) + e.segments.map { it.end }
            val expected = polyline(offset)
            assertThat(touched).hasSize(expected.size)
            touched.zip(expected).forEach { (a, b) ->
                assertThat(a.x).isWithin(tol).of(b.x)
                assertThat(a.y).isWithin(tol).of(b.y)
            }
        }
    }

    @Test
    fun `x never goes backwards along the curve`() {
        for (offset in listOf(0f, 13.7f, 500f)) {
            val xs = sampled(edge(offset)).map { it.x }
            assertThat(xs.zipWithNext().all { (a, b) -> b >= a - tol }).isTrue()
        }
    }

    // ---- y range

    @Test
    fun `y stays inside 0 to the amplitude along the whole curve`() {
        var offset = -200f
        while (offset < 2500f) {
            for (p in sampled(edge(offset))) {
                assertThat(p.y).isAtLeast(-tol)
                assertThat(p.y).isAtMost(amplitude + tol)
            }
            offset += 37f
        }
    }

    // ---- rounded, not zigzag

    @Test
    fun `every segment bends away from its straight chord`() {
        // A polyline's pieces have their control points on the chord; crests and troughs need real curvature.
        for (offset in listOf(0f, 91.3f, 700f)) {
            val e = edge(offset)
            var from = e.start
            for (seg in e.segments) {
                val chord = seg.end - from
                if (abs(chord.y) > 0.5f) {
                    val bend = maxOf(
                        abs(cross(seg.control1 - from, chord)),
                        abs(cross(seg.control2 - from, chord)),
                    )
                    assertThat(bend).isGreaterThan(1e-3f)
                }
                from = seg.end
            }
        }
    }

    @Test
    fun `tangents are continuous at every node`() {
        // The curve arriving at a node and the one leaving it point the same way, so there is no kink.
        for (offset in listOf(0f, 91.3f, 700f)) {
            val e = edge(offset)
            for (i in 1 until e.segments.size) {
                val arriving = e.segments[i - 1].end - e.segments[i - 1].control2
                val leaving = e.segments[i].control1 - e.segments[i - 1].end
                assertThat(length(arriving)).isGreaterThan(1e-3f)
                assertThat(length(leaving)).isGreaterThan(1e-3f)
                val sine = cross(arriving, leaving) / (length(arriving) * length(leaving))
                assertThat(abs(sine)).isLessThan(1e-3f)
                assertThat(dot(arriving, leaving)).isGreaterThan(0f)
            }
        }
    }

    // ---- scrolling

    @Test
    fun `a tiny scroll step moves the edge only a little`() {
        // Half a pixel of scroll may not pop the edge: no y change above half a pixel anywhere on the bar.
        val a = sampled(edge(300f))
        val b = sampled(edge(300.5f))
        var x = 0f
        while (x <= width) {
            assertThat(abs(yAt(a, x) - yAt(b, x))).isAtMost(0.5f)
            x += 5f
        }
    }

    @Test
    fun `the scroll stays seamless across the cycle wrap`() {
        // Straddle each wrap point: half a pixel either side of it must still look like one continuous edge.
        for (k in 1..2) {
            val before = sampled(edge(k * cycle - 0.25f))
            val after = sampled(edge(k * cycle + 0.25f))
            var x = 0f
            while (x <= width) {
                assertThat(abs(yAt(before, x) - yAt(after, x))).isAtMost(0.5f)
                x += 5f
            }
        }
    }

    @Test
    fun `a whole cycle later is the same curve`() {
        for (offset in listOf(0f, 91.3f, 700f)) {
            val a = sampled(edge(offset))
            val b = sampled(edge(offset + cycle))
            assertThat(b).hasSize(a.size)
            a.zip(b).forEach { (p, q) ->
                assertThat(q.x).isWithin(0.05f).of(p.x)
                assertThat(q.y).isWithin(0.05f).of(p.y)
            }
        }
    }

    // ---- validation

    @Test
    fun `a zero width is rejected`() {
        val result = runCatching { scrolledSmoothTornEdge(0f, amplitude, period, 0f) }
        assertThat(result.isFailure).isTrue()
    }
}
