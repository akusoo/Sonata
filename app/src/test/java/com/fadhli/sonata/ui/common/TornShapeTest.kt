package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Unit tests for torn shape assignment and specifications.
 *
 * Covers shape index assignment (deterministic, cyclic), shape spec validity
 * (count, corner inset ranges, distinctness), and the lookup from index to spec.
 */
class TornShapeTest {

    // ===== tornShapeIndex: deterministic and cyclic assignment =====

    @Test
    fun `tornShapeIndex returns the same index for the same key`() {
        val key = 12345L
        val index1 = tornShapeIndex(key)
        val index2 = tornShapeIndex(key)
        assertThat(index1).isEqualTo(index2)
    }

    @Test
    fun `tornShapeIndex cycles through all shapes`() {
        // Keys 0..3 should give indices 0..3 (or in some cyclic order)
        val indices = (0L until 4L).map { tornShapeIndex(it) }.toSet()
        assertThat(indices).hasSize(4)
        // All should be in the valid range
        indices.forEach { assertThat(it).isAnyOf(0, 1, 2, 3) }
    }

    @Test
    fun `tornShapeIndex with different count parameter cycles correctly`() {
        // With count=2, keys 0..3 should map to {0, 1} twice
        val indices = (0L until 8L).map { tornShapeIndex(it, count = 2) }.toList()
        // Pattern should be: 0, 1, 0, 1, 0, 1, 0, 1
        assertThat(indices).isEqualTo(listOf(0, 1, 0, 1, 0, 1, 0, 1))
    }

    @Test
    fun `tornShapeIndex handles negative keys correctly`() {
        // Negative keys should still land in [0, count)
        val index = tornShapeIndex(key = -1L)
        assertThat(index).isAtLeast(0)
        assertThat(index).isLessThan(TORN_SHAPE_COUNT)
    }

    @Test
    fun `tornShapeIndex handles large keys correctly`() {
        // Large keys should still cycle properly
        val index = tornShapeIndex(key = Long.MAX_VALUE)
        assertThat(index).isAtLeast(0)
        assertThat(index).isLessThan(TORN_SHAPE_COUNT)
    }

    @Test
    fun `tornShapeIndex key plus count gives same index as just key`() {
        val key = 5L
        val index1 = tornShapeIndex(key)
        val index2 = tornShapeIndex(key + TORN_SHAPE_COUNT)
        assertThat(index1).isEqualTo(index2)
    }

    @Test
    fun `tornShapeIndex with custom count uses that count for cycling`() {
        val key = 10L
        val index1 = tornShapeIndex(key, count = 3)
        val index2 = tornShapeIndex(key + 3, count = 3)
        assertThat(index1).isEqualTo(index2)
    }

    // ===== TornSpecs: list of specifications =====

    @Test
    fun `TornSpecs has TORN_SHAPE_COUNT entries and that count is 3 or 4`() {
        assertThat(TornSpecs).hasSize(TORN_SHAPE_COUNT)
        assertThat(TORN_SHAPE_COUNT).isAnyOf(3, 4)
    }

    @Test
    fun `TornSpecs all entries have valid corner insets`() {
        TornSpecs.forEach { spec ->
            assertThat(spec.topLeft.dx).isAtLeast(0f)
            assertThat(spec.topLeft.dx).isAtMost(0.06f)
            assertThat(spec.topLeft.dy).isAtLeast(0f)
            assertThat(spec.topLeft.dy).isAtMost(0.06f)
            assertThat(spec.topRight.dx).isAtLeast(0f)
            assertThat(spec.topRight.dx).isAtMost(0.06f)
            assertThat(spec.topRight.dy).isAtLeast(0f)
            assertThat(spec.topRight.dy).isAtMost(0.06f)
            assertThat(spec.bottomRight.dx).isAtLeast(0f)
            assertThat(spec.bottomRight.dx).isAtMost(0.06f)
            assertThat(spec.bottomRight.dy).isAtLeast(0f)
            assertThat(spec.bottomRight.dy).isAtMost(0.06f)
            assertThat(spec.bottomLeft.dx).isAtLeast(0f)
            assertThat(spec.bottomLeft.dx).isAtMost(0.06f)
            assertThat(spec.bottomLeft.dy).isAtLeast(0f)
            assertThat(spec.bottomLeft.dy).isAtMost(0.06f)
        }
    }

    @Test
    fun `each TornSpec has at least one non-zero inset component`() {
        TornSpecs.forEach { spec ->
            val hasNonZero = spec.topLeft.dx != 0f || spec.topLeft.dy != 0f ||
                spec.topRight.dx != 0f || spec.topRight.dy != 0f ||
                spec.bottomRight.dx != 0f || spec.bottomRight.dy != 0f ||
                spec.bottomLeft.dx != 0f || spec.bottomLeft.dy != 0f
            assertThat(hasNonZero).isTrue()
        }
    }

    @Test
    fun `all TornSpecs are pairwise distinct`() {
        // Create a set; if all specs are distinct, the set size equals the list size
        val specSet = TornSpecs.toSet()
        assertThat(specSet).hasSize(TornSpecs.size)
    }

    @Test
    fun `TornSpecs lookup via tornShapeIndex works for all indices`() {
        for (index in 0 until TORN_SHAPE_COUNT) {
            val key = index.toLong()
            val assignedIndex = tornShapeIndex(key)
            assertThat(assignedIndex).isEqualTo(index)
            // Should be able to look up without throwing
            val spec = TornSpecs[assignedIndex]
            assertThat(spec).isNotNull()
        }
    }

    @Test
    fun `negative keys wrap upward instead of mirroring`() {
        // floorMod: -1 is the last shape, not shape 1 (which % or abs() would give).
        assertThat(tornShapeIndex(-1L)).isEqualTo(TORN_SHAPE_COUNT - 1)
        assertThat(tornShapeIndex(-TORN_SHAPE_COUNT.toLong())).isEqualTo(0)
    }

    // ===== tornPolygon: spec -> corner points in a rect =====

    private val zeroSpec = TornSpec(CornerInset(0f, 0f), CornerInset(0f, 0f), CornerInset(0f, 0f), CornerInset(0f, 0f))

    @Test
    fun `tornPolygon with zero insets is the rect itself, clockwise from top-left`() {
        val p = tornPolygon(zeroSpec, left = 10f, top = 20f, width = 100f, height = 200f)
        assertThat(p).usingTolerance(0.001).containsExactly(10f, 20f, 110f, 20f, 110f, 220f, 10f, 220f).inOrder()
    }

    @Test
    fun `tornPolygon pulls each corner diagonally inward by its own fractions`() {
        val spec = TornSpec(
            topLeft = CornerInset(0.04f, 0.02f),
            topRight = CornerInset(0.01f, 0.05f),
            bottomRight = CornerInset(0.05f, 0.01f),
            bottomLeft = CornerInset(0.02f, 0.04f),
        )
        val p = tornPolygon(spec, left = 0f, top = 0f, width = 100f, height = 200f)
        assertThat(p).usingTolerance(0.001).containsExactly(
            4f, 4f, // TL: x + 0.04*w, y + 0.02*h
            99f, 10f, // TR: x+w - 0.01*w, y + 0.05*h
            95f, 198f, // BR: x+w - 0.05*w, y+h - 0.01*h
            2f, 192f, // BL: x + 0.02*w, y+h - 0.04*h
        ).inOrder()
    }

    @Test
    fun `every TornSpec polygon stays inside the rect and keeps most of its area`() {
        for (spec in TornSpecs) {
            val p = tornPolygon(spec, left = 0f, top = 0f, width = 100f, height = 100f)
            for (i in p.indices step 2) {
                assertThat(p[i]).isAtLeast(0f)
                assertThat(p[i]).isAtMost(100f)
                assertThat(p[i + 1]).isAtLeast(0f)
                assertThat(p[i + 1]).isAtMost(100f)
            }
            // Shoelace area: a "few percent" cut, never a mangled tile.
            var twiceArea = 0f
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                twiceArea += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1]
            }
            assertThat(twiceArea / 2f).isGreaterThan(0.85f * 100f * 100f)
        }
    }

    // ===== centerCropRect: which part of the art is visible under ContentScale.Crop =====

    @Test
    fun `centerCropRect of matching aspect is the whole source`() {
        val r = centerCropRect(srcWidth = 166, srcHeight = 166, dstWidth = 126, dstHeight = 126)
        assertThat(listOf(r.left, r.top, r.width, r.height)).containsExactly(0f, 0f, 166f, 166f).inOrder()
    }

    @Test
    fun `centerCropRect of a wide source crops the sides equally`() {
        // 200x100 into a square: scale = max(50/200, 50/100) = 0.5, so 100x100 of the source is visible.
        val r = centerCropRect(srcWidth = 200, srcHeight = 100, dstWidth = 50, dstHeight = 50)
        assertThat(listOf(r.left, r.top, r.width, r.height)).containsExactly(50f, 0f, 100f, 100f).inOrder()
    }

    @Test
    fun `centerCropRect of a tall source crops top and bottom equally`() {
        val r = centerCropRect(srcWidth = 100, srcHeight = 200, dstWidth = 50, dstHeight = 50)
        assertThat(listOf(r.left, r.top, r.width, r.height)).containsExactly(0f, 50f, 100f, 100f).inOrder()
    }

    @Test
    fun `centerCropRect honours a non-square destination`() {
        // 100x100 source into a 2:1 destination: only a 100x50 band is visible.
        val r = centerCropRect(srcWidth = 100, srcHeight = 100, dstWidth = 200, dstHeight = 100)
        assertThat(listOf(r.left, r.top, r.width, r.height)).containsExactly(0f, 25f, 100f, 50f).inOrder()
    }

    @Test
    fun `centerCropRect rejects non-positive sizes`() {
        for (bad in listOf(intArrayOf(0, 10, 10, 10), intArrayOf(10, 0, 10, 10), intArrayOf(10, 10, 0, 10), intArrayOf(10, 10, 10, -1))) {
            val threw = try {
                centerCropRect(bad[0], bad[1], bad[2], bad[3])
                false
            } catch (_: IllegalArgumentException) {
                true
            }
            assertThat(threw).isTrue()
        }
    }

    // ===== isInsideConvexPolygon: keeps placeholder dots off the cut corners =====

    private val square = floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 0f, 10f) // clockwise on screen (y down)

    @Test
    fun `isInsideConvexPolygon accepts interior and rejects exterior points`() {
        assertThat(isInsideConvexPolygon(5f, 5f, square)).isTrue()
        assertThat(isInsideConvexPolygon(-1f, 5f, square)).isFalse()
        assertThat(isInsideConvexPolygon(5f, 11f, square)).isFalse()
        assertThat(isInsideConvexPolygon(11f, 11f, square)).isFalse()
    }

    @Test
    fun `isInsideConvexPolygon margin demands clearance from every edge`() {
        assertThat(isInsideConvexPolygon(0.5f, 5f, square, margin = 0f)).isTrue()
        assertThat(isInsideConvexPolygon(0.5f, 5f, square, margin = 1f)).isFalse()
        assertThat(isInsideConvexPolygon(5f, 9.5f, square, margin = 1f)).isFalse()
        assertThat(isInsideConvexPolygon(5f, 5f, square, margin = 1f)).isTrue()
    }

    @Test
    fun `isInsideConvexPolygon excludes a cut corner that the plain rect would include`() {
        // Top-left corner pulled well inward: (0.5, 0.5) is inside the rect but in the cut-off wedge.
        val cut = tornPolygon(
            TornSpec(CornerInset(0.4f, 0.4f), CornerInset(0f, 0f), CornerInset(0f, 0f), CornerInset(0f, 0f)),
            left = 0f, top = 0f, width = 10f, height = 10f,
        )
        assertThat(isInsideConvexPolygon(0.5f, 0.5f, cut)).isFalse()
        assertThat(isInsideConvexPolygon(5f, 5f, cut)).isTrue()
    }

    @Test
    fun `every TornSpec polygon is convex and clockwise, as isInsideConvexPolygon assumes`() {
        for (spec in TornSpecs) {
            val p = tornPolygon(spec, left = 0f, top = 0f, width = 100f, height = 100f)
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                val k = (i + 2) % 4
                val cross = (p[j * 2] - p[i * 2]) * (p[k * 2 + 1] - p[j * 2 + 1]) -
                    (p[j * 2 + 1] - p[i * 2 + 1]) * (p[k * 2] - p[j * 2])
                // Same sign at every vertex = convex; positive = clockwise with y down.
                assertThat(cross).isGreaterThan(0f)
            }
        }
    }
}
