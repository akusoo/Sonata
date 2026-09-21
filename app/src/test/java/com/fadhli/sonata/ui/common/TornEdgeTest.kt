package com.fadhli.sonata.ui.common

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Unit tests for the torn edge point generator.
 *
 * Covers polyline generation for a gentle irregular wave (torn top edge of a bar):
 * determinism, x/y bounds, boundary points, and pattern characteristics.
 */
class TornEdgeTest {

    // ===== Basic structure: x and y bounds =====

    @Test
    fun `first point x is 0`() {
        val points = tornEdgePoints(widthPx = 100f, amplitudePx = 10f)
        assertThat(points).isNotEmpty()
        assertThat(points.first().x).isEqualTo(0f)
    }

    @Test
    fun `last point x equals widthPx`() {
        val points = tornEdgePoints(widthPx = 100f, amplitudePx = 10f)
        assertThat(points).isNotEmpty()
        assertThat(points.last().x).isEqualTo(100f)
    }

    @Test
    fun `x is monotonically non-decreasing`() {
        val points = tornEdgePoints(widthPx = 200f, amplitudePx = 15f)
        for (i in 0 until points.size - 1) {
            assertThat(points[i].x).isAtMost(points[i + 1].x)
        }
    }

    @Test
    fun `all y values are within 0 to amplitudePx`() {
        val amplitudePx = 8f
        val points = tornEdgePoints(widthPx = 150f, amplitudePx = amplitudePx)
        val tolerance = 1e-3f
        for (point in points) {
            assertThat(point.y).isAtLeast(-tolerance)
            assertThat(point.y).isAtMost(amplitudePx + tolerance)
        }
    }

    // ===== Determinism =====

    @Test
    fun `same width and amplitude always returns the same points`() {
        val call1 = tornEdgePoints(widthPx = 100f, amplitudePx = 6f)
        val call2 = tornEdgePoints(widthPx = 100f, amplitudePx = 6f)
        assertThat(call1).isEqualTo(call2)
    }

    @Test
    fun `determinism holds across multiple calls`() {
        val firstCall = tornEdgePoints(widthPx = 300f, amplitudePx = 12f)
        val secondCall = tornEdgePoints(widthPx = 300f, amplitudePx = 12f)
        val thirdCall = tornEdgePoints(widthPx = 300f, amplitudePx = 12f)
        assertThat(firstCall).isEqualTo(secondCall)
        assertThat(secondCall).isEqualTo(thirdCall)
    }

    // ===== Width boundaries =====

    @Test
    fun `very narrow width returns at least 2 points`() {
        val points = tornEdgePoints(widthPx = 10f, amplitudePx = 5f)
        assertThat(points.size).isAtLeast(2)
    }

    @Test
    fun `narrow width points span from x=0 to widthPx`() {
        val points = tornEdgePoints(widthPx = 10f, amplitudePx = 3f)
        assertThat(points.first().x).isEqualTo(0f)
        assertThat(points.last().x).isEqualTo(10f)
    }

    @Test
    fun `wide width returns a reasonable bounded number of points`() {
        val widthPx = 4000f
        val points = tornEdgePoints(widthPx = widthPx, amplitudePx = 20f)
        // Expect no more than widthPx / 10 + 2, based on irregular period of 40-55dp
        val upperBound = (widthPx / 10f + 2).toInt()
        assertThat(points.size).isAtMost(upperBound)
    }

    @Test
    fun `wide width returns more points than narrower width`() {
        val pointsNarrow = tornEdgePoints(widthPx = 400f, amplitudePx = 10f)
        val pointsWide = tornEdgePoints(widthPx = 4000f, amplitudePx = 10f)
        assertThat(pointsWide.size).isGreaterThan(pointsNarrow.size)
    }

    // ===== Input validation =====

    @Test
    fun `zero width throws IllegalArgumentException`() {
        val threw = try {
            tornEdgePoints(widthPx = 0f, amplitudePx = 5f)
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertThat(threw).isTrue()
    }

    @Test
    fun `negative width throws IllegalArgumentException`() {
        val threw = try {
            tornEdgePoints(widthPx = -10f, amplitudePx = 5f)
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertThat(threw).isTrue()
    }

    @Test
    fun `negative amplitude throws IllegalArgumentException`() {
        val threw = try {
            tornEdgePoints(widthPx = 100f, amplitudePx = -3f)
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertThat(threw).isTrue()
    }

    // ===== Flat edge (zero amplitude) =====

    @Test
    fun `zero amplitude returns all y values as 0`() {
        val points = tornEdgePoints(widthPx = 100f, amplitudePx = 0f)
        for (point in points) {
            assertThat(point.y).isEqualTo(0f)
        }
    }

    @Test
    fun `zero amplitude still has first x=0 and last x=widthPx`() {
        val points = tornEdgePoints(widthPx = 100f, amplitudePx = 0f)
        assertThat(points.first().x).isEqualTo(0f)
        assertThat(points.last().x).isEqualTo(100f)
    }

    // ===== Wave characteristics (when amplitude > 0) =====

    @Test
    fun `with positive amplitude, y values are not all equal`() {
        val points = tornEdgePoints(widthPx = 200f, amplitudePx = 8f)
        val yValues = points.map { it.y }.toSet()
        assertThat(yValues.size).isGreaterThan(1)
    }

    @Test
    fun `wave has valleys near bottom and peaks near top`() {
        val amplitudePx = 10f
        val points = tornEdgePoints(widthPx = 300f, amplitudePx = amplitudePx)
        val yValues = points.map { it.y }
        // Should have both low valleys (< 0.2 * amplitude)
        val hasLowValley = yValues.any { it < 0.2f * amplitudePx }
        // Should have high peaks (> 0.8 * amplitude)
        val hasHighPeak = yValues.any { it > 0.8f * amplitudePx }
        assertThat(hasLowValley).isTrue()
        assertThat(hasHighPeak).isTrue()
    }

    // ===== Pattern irregularity =====

    @Test
    fun `x spacing is not uniform (irregular pattern)`() {
        val points = tornEdgePoints(widthPx = 500f, amplitudePx = 12f)
        // Collect x deltas between consecutive points
        val xDeltas = mutableListOf<Float>()
        for (i in 0 until points.size - 1) {
            xDeltas.add(points[i + 1].x - points[i].x)
        }
        // If the pattern were uniform, all deltas would be equal
        val uniqueDeltas = xDeltas.toSet()
        assertThat(uniqueDeltas.size).isGreaterThan(1)
    }

    @Test
    fun `y spacing varies across the wave`() {
        val points = tornEdgePoints(widthPx = 400f, amplitudePx = 10f)
        // Collect y deltas between consecutive points
        val yDeltas = mutableListOf<Float>()
        for (i in 0 until points.size - 1) {
            yDeltas.add((points[i + 1].y - points[i].y).let { if (it < 0) -it else it })
        }
        // There should be variation in how much y changes
        val uniqueDeltas = yDeltas.filter { it > 0.001f }.toSet()
        assertThat(uniqueDeltas.size).isGreaterThan(1)
    }

    // ===== Period and scaling =====

    @Test
    fun `period scales with width roughly 40 to 55 dp equivalent`() {
        // A rough heuristic: for reasonable widths, point count should scale
        // with width / (period in px).
        val pointsAt200 = tornEdgePoints(widthPx = 200f, amplitudePx = 8f)
        val pointsAt400 = tornEdgePoints(widthPx = 400f, amplitudePx = 8f)
        // If period is ~50 dp, then doubling width should roughly double point count.
        // Allow some variance but should be monotonic.
        assertThat(pointsAt400.size).isGreaterThan(pointsAt200.size)
    }
}
