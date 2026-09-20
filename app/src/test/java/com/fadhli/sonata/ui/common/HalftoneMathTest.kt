package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Unit tests for the pure math behind halftone rendering:
 * grid layout, luminance calculation, dot radius mapping, and cache keys.
 *
 * These tests cover the logic that can be tested without android.graphics
 * (no Canvas, Path, or Bitmap drawing). Grid construction, luminance averaging,
 * and radius calculation are all pure functions and are tested exhaustively.
 *
 * Drawing itself (rendering dots via Canvas/Path) is verified separately on
 * the emulator with screenshots, not unit-tested here per docs/CONVENTIONS.md.
 */
class HalftoneMathTest {

    // ===== HalftoneGrid: dimensions and calculations =====

    @Test
    fun `HalftoneGrid with exact multiple of cell size has exact dimensions`() {
        val grid = HalftoneGrid(widthPx = 100, heightPx = 100, cellPx = 10f)
        assertThat(grid.columns).isEqualTo(10)
        assertThat(grid.rows).isEqualTo(10)
        assertThat(grid.outputWidth).isEqualTo(100)
        assertThat(grid.outputHeight).isEqualTo(100)
    }

    @Test
    fun `HalftoneGrid rounds up non-multiple dimensions`() {
        // 105 / 10 = 10.5, ceil = 11
        val grid = HalftoneGrid(widthPx = 105, heightPx = 95, cellPx = 10f)
        assertThat(grid.columns).isEqualTo(11)
        assertThat(grid.rows).isEqualTo(10) // 95 / 10 = 9.5, ceil = 10
        assertThat(grid.outputWidth).isEqualTo(105)
        assertThat(grid.outputHeight).isEqualTo(95)
    }

    @Test
    fun `HalftoneGrid with fractional cell size rounds up correctly`() {
        // 100 / 5.25 ≈ 19.05, ceil = 20
        val grid = HalftoneGrid(widthPx = 100, heightPx = 100, cellPx = 5.25f)
        assertThat(grid.columns).isEqualTo(20)
        assertThat(grid.rows).isEqualTo(20)
    }

    @Test
    fun `HalftoneGrid with cell larger than bitmap results in 1x1 grid`() {
        val grid = HalftoneGrid(widthPx = 48, heightPx = 48, cellPx = 100f)
        assertThat(grid.columns).isEqualTo(1)
        assertThat(grid.rows).isEqualTo(1)
    }

    @Test
    fun `HalftoneGrid with non-square bitmap calculates each dimension independently`() {
        val grid = HalftoneGrid(widthPx = 240, heightPx = 48, cellPx = 5f)
        assertThat(grid.columns).isEqualTo(48) // 240 / 5 = 48
        assertThat(grid.rows).isEqualTo(10) // 48 / 5 = 9.6, ceil = 10
    }

    @Test
    fun `HalftoneGrid throws on invalid widthPx`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            HalftoneGrid(widthPx = 0, heightPx = 100, cellPx = 5f)
        }
        assertThat(e.message).contains("widthPx > 0")
    }

    @Test
    fun `HalftoneGrid throws on invalid heightPx`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            HalftoneGrid(widthPx = 100, heightPx = -1, cellPx = 5f)
        }
        assertThat(e.message).contains("heightPx > 0")
    }

    @Test
    fun `HalftoneGrid throws on invalid cellPx`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            HalftoneGrid(widthPx = 100, heightPx = 100, cellPx = 0f)
        }
        assertThat(e.message).contains("cellPx >= 1f")
    }

    @Test
    fun `HalftoneGrid throws on cellPx less than 1f`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            HalftoneGrid(widthPx = 100, heightPx = 100, cellPx = 0.5f)
        }
        assertThat(e.message).contains("cellPx >= 1f")
    }

    // ===== luminance: ARGB to luminance mapping =====

    @Test
    fun `luminance of black is 0`() {
        // ARGB: 0xFF000000 (fully opaque black)
        assertThat(luminance(0xFF000000.toInt())).isWithin(0.001f).of(0f)
    }

    @Test
    fun `luminance of white is 1`() {
        // ARGB: 0xFFFFFFFF (fully opaque white)
        assertThat(luminance(0xFFFFFFFF.toInt())).isWithin(0.001f).of(1f)
    }

    @Test
    fun `luminance of pure green is brighter than pure red`() {
        val red = luminance(0xFFFF0000.toInt()) // R=255, G=0, B=0
        val green = luminance(0xFF00FF00.toInt()) // R=0, G=255, B=0
        assertThat(green).isGreaterThan(red)
    }

    @Test
    fun `luminance of pure red is brighter than pure blue`() {
        val red = luminance(0xFFFF0000.toInt()) // R=255, G=0, B=0
        val blue = luminance(0xFF0000FF.toInt()) // R=0, G=0, B=255
        assertThat(red).isGreaterThan(blue)
    }

    @Test
    fun `luminance ignores alpha channel`() {
        val transparent = luminance(0x80FFFFFF.toInt()) // 50% alpha, white RGB
        val opaque = luminance(0xFFFFFFFF.toInt()) // 100% alpha, white RGB
        assertThat(transparent).isWithin(0.001f).of(opaque)
    }

    @Test
    fun `luminance uses correct Rec709 weights`() {
        // Pure R: 255 * 0.2126 / 255 = 0.2126
        val r = luminance(0xFFFF0000.toInt())
        assertThat(r).isWithin(0.001f).of(0.2126f)

        // Pure G: 255 * 0.7152 / 255 = 0.7152
        val g = luminance(0xFF00FF00.toInt())
        assertThat(g).isWithin(0.001f).of(0.7152f)

        // Pure B: 255 * 0.0722 / 255 = 0.0722
        val b = luminance(0xFF0000FF.toInt())
        assertThat(b).isWithin(0.001f).of(0.0722f)
    }

    // ===== cellLuminance: mean luminance over a cell =====

    @Test
    fun `cellLuminance of all-black cell is 0`() {
        val pixels = IntArray(100) { 0xFF000000.toInt() }
        val lum = cellLuminance(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        assertThat(lum).isWithin(0.001f).of(0f)
    }

    @Test
    fun `cellLuminance of all-white cell is 1`() {
        val pixels = IntArray(100) { 0xFFFFFFFF.toInt() }
        val lum = cellLuminance(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        assertThat(lum).isWithin(0.001f).of(1f)
    }

    @Test
    fun `cellLuminance of half-black-half-white is around 0_5`() {
        // 50 black pixels + 50 white pixels
        val pixels = IntArray(100) { index ->
            if (index < 50) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val lum = cellLuminance(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        assertThat(lum).isWithin(0.01f).of(0.5f)
    }

    @Test
    fun `cellLuminance picks the pixels of the requested column`() {
        // 20x10 bitmap: left 10 columns black, right 10 columns white.
        val pixels = IntArray(20 * 10) { i -> if (i % 20 < 10) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        assertThat(cellLuminance(pixels, width = 20, height = 10, column = 0, row = 0, cellPx = 10f))
            .isWithin(0.001f).of(0f)
        assertThat(cellLuminance(pixels, width = 20, height = 10, column = 1, row = 0, cellPx = 10f))
            .isWithin(0.001f).of(1f)
    }

    @Test
    fun `cellLuminance picks the pixels of the requested row`() {
        // 10x20 bitmap: top 10 rows white, bottom 10 rows black.
        val pixels = IntArray(10 * 20) { i -> if (i / 10 < 10) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() }
        assertThat(cellLuminance(pixels, width = 10, height = 20, column = 0, row = 0, cellPx = 10f))
            .isWithin(0.001f).of(1f)
        assertThat(cellLuminance(pixels, width = 10, height = 20, column = 0, row = 1, cellPx = 10f))
            .isWithin(0.001f).of(0f)
    }

    @Test
    fun `cellLuminance averages only the in-bounds pixels of a partial edge cell`() {
        // 15x10 bitmap, cell 10: column 1 spans x in [10, 20) but the bitmap ends at 15,
        // so only the 5 in-bounds columns (all black here) count. An implementation that
        // wraps past the row edge would pick up the next row's white pixels; one that
        // averages over the full cell area would dilute the mean.
        val pixels = IntArray(15 * 10) { i -> if (i % 15 >= 10) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val lum = cellLuminance(pixels, width = 15, height = 10, column = 1, row = 0, cellPx = 10f)
        assertThat(lum).isWithin(0.001f).of(0f)
    }

    @Test
    fun `cellLuminance of a partial cell in both axes stays in range`() {
        val pixels = IntArray(15 * 15) { 0xFFFFFFFF.toInt() }
        val lum = cellLuminance(pixels, width = 15, height = 15, column = 1, row = 1, cellPx = 10f)
        assertThat(lum).isWithin(0.001f).of(1f)
    }

    @Test
    fun `cellLuminance of a cell entirely outside the bitmap is white and does not read out of bounds`() {
        // All-black bitmap: if any pixel were read the mean would drop below 1.
        val pixels = IntArray(48 * 48) { 0xFF000000.toInt() }
        assertThat(cellLuminance(pixels, width = 48, height = 48, column = 100, row = 100, cellPx = 5f)).isEqualTo(1f)
        assertThat(cellLuminance(pixels, width = 48, height = 48, column = 10, row = 0, cellPx = 5f)).isEqualTo(1f)
    }

    // ===== halftoneRadius: luminance to radius mapping =====

    @Test
    fun `halftoneRadius for white (luminance=1) is 0`() {
        val radius = halftoneRadius(luminance = 1f, cellPx = 10f)
        assertThat(radius).isWithin(0.01f).of(0f)
    }

    @Test
    fun `halftoneRadius for black (luminance=0) is half a cell so dots stay dots`() {
        // Device finding: a full-coverage max radius (cell * sqrt(2)/2) fused dark
        // covers into solid slabs. Capped at half a cell, the darkest dots are just
        // tangent to their neighbours — still a dot grid, never a fill.
        val cellPx = 10f
        val radius = halftoneRadius(luminance = 0f, cellPx = cellPx)
        assertThat(radius).isWithin(0.01f).of(cellPx * 0.5f)
    }

    @Test
    fun `halftoneRadius never lets neighbouring dots overlap`() {
        val cellPx = 8f
        for (lum in listOf(0f, 0.05f, 0.5f, 1f)) {
            // Two dots in adjacent cells have centres cellPx apart; radii sum must not exceed that.
            assertThat(halftoneRadius(lum, cellPx) * 2f).isAtMost(cellPx)
        }
    }

    // ===== stretchLuminances: per-image levels =====

    @Test
    fun `stretchLuminances of a flat image is left alone`() {
        // No contrast to stretch: amplifying noise would turn a flat cover into speckle.
        val flat = FloatArray(50) { 0.4f }
        assertThat(stretchLuminances(flat)).usingTolerance(0.0001).containsExactly(*flat.toTypedArray()).inOrder()
    }

    @Test
    fun `stretchLuminances spreads a narrow range over 0 to 1`() {
        // A dark cover: all cells between 0.1 and 0.3.
        val dark = FloatArray(101) { 0.1f + 0.2f * it / 100f }
        val stretched = stretchLuminances(dark)
        assertThat(stretched.min()).isWithin(0.0001f).of(0f)
        assertThat(stretched.max()).isWithin(0.0001f).of(1f)
    }

    @Test
    fun `stretchLuminances preserves order`() {
        val input = floatArrayOf(0.9f, 0.1f, 0.5f, 0.3f, 0.7f, 0.2f, 0.8f, 0.4f, 0.6f, 0.15f)
        val stretched = stretchLuminances(input)
        for (i in input.indices) {
            for (j in input.indices) {
                if (input[i] < input[j]) assertThat(stretched[i]).isAtMost(stretched[j])
            }
        }
    }

    @Test
    fun `stretchLuminances ignores a lone outlier instead of letting it compress everything`() {
        // 99 dark cells (0.1..0.3) and one blown-out highlight at 1.0. With a plain
        // min/max stretch the 0.3 cell would land at ~0.22; the percentile clip keeps it near 1.
        val input = FloatArray(100) { if (it == 99) 1f else 0.1f + 0.2f * it / 98f }
        val stretched = stretchLuminances(input)
        assertThat(stretched[98]).isAtLeast(0.9f)
    }

    @Test
    fun `stretchLuminances stays in 0 to 1 keeps its size and does not mutate the input`() {
        val input = floatArrayOf(0.05f, 0.5f, 0.95f, 0.2f, 0.7f)
        val copy = input.copyOf()
        val stretched = stretchLuminances(input)
        assertThat(stretched.size).isEqualTo(input.size)
        stretched.forEach {
            assertThat(it).isAtLeast(0f)
            assertThat(it).isAtMost(1f)
        }
        assertThat(input).isEqualTo(copy)
    }

    @Test
    fun `stretchLuminances of empty and single-cell input is safe`() {
        assertThat(stretchLuminances(FloatArray(0))).isEmpty()
        assertThat(stretchLuminances(floatArrayOf(0.3f))).usingTolerance(0.0001).containsExactly(0.3f)
    }

    @Test
    fun `halftoneRadius is monotonic non-increasing in luminance`() {
        val cellPx = 5f
        val luminances = listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)
        val radii = luminances.map { halftoneRadius(it, cellPx) }
        // Darker -> bigger dot: strictly decreasing across the whole 0..1 range.
        for (i in 1 until radii.size) {
            assertThat(radii[i]).isLessThan(radii[i - 1])
        }
    }

    @Test
    fun `halftoneRadius scales linearly with cellPx`() {
        val lum = 0.5f
        val r1 = halftoneRadius(lum, cellPx = 5f)
        val r2 = halftoneRadius(lum, cellPx = 10f)
        // r2 should be 2x r1
        assertThat(r2).isWithin(0.01f).of(r1 * 2f)
    }

    @Test
    fun `halftoneRadius clamps out-of-range luminance to 0_1`() {
        val cellPx = 5f
        val r_low = halftoneRadius(-0.5f, cellPx)
        val r_zero = halftoneRadius(0f, cellPx)
        val r_high = halftoneRadius(1.5f, cellPx)
        val r_one = halftoneRadius(1f, cellPx)
        // Clamped -0.5 should behave like 0 (black)
        assertThat(r_low).isWithin(0.01f).of(r_zero)
        // Clamped 1.5 should behave like 1 (white)
        assertThat(r_high).isWithin(0.01f).of(r_one)
    }

    // ===== placeholderDotRadius =====

    @Test
    fun `placeholderDotRadius scales linearly with cellPx`() {
        assertThat(placeholderDotRadius(10f)).isWithin(0.001f).of(2f * placeholderDotRadius(5f))
    }

    @Test
    fun `placeholderDotRadius stays in the spec band of 1_3 to 1_6 per 5_5 cell`() {
        // Spec: ~1.3-1.6dp dots in a 5-6dp cell, i.e. roughly 0.22-0.30 of the cell.
        for (cellPx in listOf(5f, 5.5f, 6f, 12f, 24f)) {
            val ratio = placeholderDotRadius(cellPx) / cellPx
            assertThat(ratio).isAtLeast(0.22f)
            assertThat(ratio).isAtMost(0.30f)
        }
    }

    // ===== cellSizeInSourcePx: cell in destination pixels -> the bitmap's own pixels =====
    //
    // Device finding: Coil's thumbnail arrives larger than the tile (166px for a 126px tile), and
    // ContentScale.Crop then shrinks it, so a cell laid out in bitmap pixels shows up smaller than
    // asked for. The transformation works in bitmap pixels, so the cell must be converted.

    @Test
    fun `cellSizeInSourcePx is unchanged when the bitmap already matches the destination`() {
        assertThat(cellSizeInSourcePx(cellPx = 9f, srcWidth = 126, srcHeight = 126, dstWidth = 126, dstHeight = 126))
            .isWithin(0.001f).of(9f)
    }

    @Test
    fun `cellSizeInSourcePx grows when the bitmap is larger than the destination`() {
        // 166px source shown in a 126px tile: one source pixel is 126/166 of a destination pixel,
        // so a 9px destination cell spans 9 * 166/126 source pixels.
        assertThat(cellSizeInSourcePx(cellPx = 9f, srcWidth = 166, srcHeight = 166, dstWidth = 126, dstHeight = 126))
            .isWithin(0.01f).of(9f * 166f / 126f)
    }

    @Test
    fun `cellSizeInSourcePx shrinks when the bitmap is smaller than the destination`() {
        // 100px source blown up to 200px: a source pixel is 2 destination pixels wide.
        assertThat(cellSizeInSourcePx(cellPx = 10f, srcWidth = 100, srcHeight = 100, dstWidth = 200, dstHeight = 200))
            .isWithin(0.001f).of(5f)
    }

    @Test
    fun `cellSizeInSourcePx uses the crop scale of a non-square source`() {
        // 200x100 into 50x50 under Crop scales by max(50/200, 50/100) = 0.5.
        assertThat(cellSizeInSourcePx(cellPx = 10f, srcWidth = 200, srcHeight = 100, dstWidth = 50, dstHeight = 50))
            .isWithin(0.001f).of(20f)
    }

    @Test
    fun `cellSizeInSourcePx never drops below one source pixel`() {
        // A huge upscale would otherwise give a sub-pixel cell that HalftoneGrid rejects.
        assertThat(cellSizeInSourcePx(cellPx = 2f, srcWidth = 10, srcHeight = 10, dstWidth = 1000, dstHeight = 1000))
            .isAtLeast(1f)
    }

    // ===== halftoneCacheKey =====

    @Test
    fun `halftoneCacheKey is identical for identical parameters`() {
        val key1 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        val key2 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        assertThat(key1).isEqualTo(key2)
    }

    @Test
    fun `halftoneCacheKey differs when cellPx changes`() {
        val key1 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        val key2 = halftoneCacheKey(cellPx = 5.5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        assertThat(key1).isNotEqualTo(key2)
    }

    @Test
    fun `halftoneCacheKey differs when inkArgb changes`() {
        val key1 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        val key2 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFFFF0000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        assertThat(key1).isNotEqualTo(key2)
    }

    @Test
    fun `halftoneCacheKey differs when paperArgb changes`() {
        val key1 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        val key2 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFEEEEEE.toInt(), shapeIndex = 0)
        assertThat(key1).isNotEqualTo(key2)
    }

    @Test
    fun `halftoneCacheKey differs when shapeIndex changes`() {
        // The torn shape is baked into the bitmap, so two shapes must never share a cache entry.
        val key1 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 0)
        val key2 = halftoneCacheKey(cellPx = 5f, inkArgb = 0xFF000000.toInt(), paperArgb = 0xFFFFFFFF.toInt(), shapeIndex = 1)
        assertThat(key1).isNotEqualTo(key2)
    }

    // ===== Helper =====

    private inline fun <reified T : Exception> assertThrows(
        exceptionClass: Class<T>,
        block: () -> Unit,
    ): T {
        return try {
            block()
            throw AssertionError("Expected ${exceptionClass.simpleName} but no exception was thrown")
        } catch (e: Exception) {
            if (exceptionClass.isInstance(e)) {
                @Suppress("UNCHECKED_CAST")
                e as T
            } else {
                throw e
            }
        }
    }
}
