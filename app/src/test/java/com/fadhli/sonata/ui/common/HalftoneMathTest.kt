package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Unit tests for the pure math behind halftone rendering: grid layout, luminance,
 * the per-cell average colour that each dot is drawn in, the near-constant dot
 * radius band, and cache keys.
 *
 * These tests cover the logic that can be tested without android.graphics
 * (no Canvas, Path, or Bitmap drawing). All of it is pure functions.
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

    // ===== cellAverageColor: mean colour of the source pixels in a cell =====

    private fun solid(count: Int, argb: Int) = IntArray(count) { argb }

    @Test
    fun `cellAverageColor of a solid cell is that colour`() {
        val pixels = solid(100, 0xFFCC3366.toInt())
        assertThat(cellAverageColor(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f))
            .isEqualTo(0xFFCC3366.toInt())
    }

    @Test
    fun `cellAverageColor averages each channel independently`() {
        // Half pure red, half pure blue: R and B land at ~half, G stays 0. A luminance
        // (gray) average would lose the hue, which is the whole point of the colour dots.
        val pixels = IntArray(100) { if (it < 50) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
        val avg = cellAverageColor(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        // 127.5 rounds half up.
        assertThat(avg.channel(16)).isEqualTo(128)
        assertThat(avg.channel(8)).isEqualTo(0)
        assertThat(avg.channel(0)).isEqualTo(128)
    }

    @Test
    fun `cellAverageColor of black and white halves is mid gray`() {
        val pixels = IntArray(100) { if (it < 50) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val avg = cellAverageColor(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        for (shift in listOf(16, 8, 0)) assertThat(avg.channel(shift)).isEqualTo(128)
    }

    @Test
    fun `cellAverageColor is always opaque and ignores source alpha`() {
        val pixels = solid(100, 0x40112233)
        assertThat(cellAverageColor(pixels, width = 10, height = 10, column = 0, row = 0, cellPx = 10f))
            .isEqualTo(0xFF112233.toInt())
    }

    @Test
    fun `cellAverageColor of black is opaque black and never collides with NO_CELL_COLOR`() {
        // NO_CELL_COLOR is transparent black (0); opaque black must stay distinguishable from it,
        // or the transform loop would skip every black dot.
        val black = cellAverageColor(solid(100, 0xFF000000.toInt()), width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        assertThat(black).isEqualTo(0xFF000000.toInt())
        assertThat(black).isNotEqualTo(NO_CELL_COLOR)
        val transparentBlack = cellAverageColor(solid(100, 0), width = 10, height = 10, column = 0, row = 0, cellPx = 10f)
        assertThat(transparentBlack).isNotEqualTo(NO_CELL_COLOR)
    }

    @Test
    fun `cellAverageColor picks the pixels of the requested column`() {
        // 20x10 bitmap: left 10 columns red, right 10 columns green.
        val pixels = IntArray(20 * 10) { i -> if (i % 20 < 10) 0xFFFF0000.toInt() else 0xFF00FF00.toInt() }
        assertThat(cellAverageColor(pixels, width = 20, height = 10, column = 0, row = 0, cellPx = 10f))
            .isEqualTo(0xFFFF0000.toInt())
        assertThat(cellAverageColor(pixels, width = 20, height = 10, column = 1, row = 0, cellPx = 10f))
            .isEqualTo(0xFF00FF00.toInt())
    }

    @Test
    fun `cellAverageColor picks the pixels of the requested row`() {
        // 10x20 bitmap: top 10 rows red, bottom 10 rows blue.
        val pixels = IntArray(10 * 20) { i -> if (i / 10 < 10) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
        assertThat(cellAverageColor(pixels, width = 10, height = 20, column = 0, row = 0, cellPx = 10f))
            .isEqualTo(0xFFFF0000.toInt())
        assertThat(cellAverageColor(pixels, width = 10, height = 20, column = 0, row = 1, cellPx = 10f))
            .isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `cellAverageColor averages only the in-bounds pixels of a partial edge cell`() {
        // 15x10 bitmap, cell 10: column 1 spans x in [10, 20) but the bitmap ends at 15, so only
        // the 5 in-bounds columns (all blue here) count. Wrapping into the next row would pick
        // up red; averaging over the full cell area would dilute the blue.
        val pixels = IntArray(15 * 10) { i -> if (i % 15 >= 10) 0xFF0000FF.toInt() else 0xFFFF0000.toInt() }
        assertThat(cellAverageColor(pixels, width = 15, height = 10, column = 1, row = 0, cellPx = 10f))
            .isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `cellAverageColor with a fractional cell shares the rounded edge between neighbours`() {
        // 5x1 bitmap, cell 2.5: column 0 is x in [0, 3), column 1 is [3, 5) (edge 2.5 rounds up
        // to 3). Red in 0..2 and blue in 3..4 means each cell is pure: no gap, no double count.
        val pixels = IntArray(5) { if (it < 3) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
        assertThat(cellAverageColor(pixels, width = 5, height = 1, column = 0, row = 0, cellPx = 2.5f))
            .isEqualTo(0xFFFF0000.toInt())
        assertThat(cellAverageColor(pixels, width = 5, height = 1, column = 1, row = 0, cellPx = 2.5f))
            .isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `cellAverageColor of a cell entirely outside the bitmap is NO_CELL_COLOR and does not read out of bounds`() {
        val pixels = solid(48 * 48, 0xFF112233.toInt())
        assertThat(cellAverageColor(pixels, width = 48, height = 48, column = 100, row = 100, cellPx = 5f))
            .isEqualTo(NO_CELL_COLOR)
        assertThat(cellAverageColor(pixels, width = 48, height = 48, column = 10, row = 0, cellPx = 5f))
            .isEqualTo(NO_CELL_COLOR)
    }

    private fun Int.channel(shift: Int) = (this shr shift) and 0xFF

    // ===== halftoneRadius: near-constant dots, luminance only nudges the size =====
    //
    // Fadli's call (3b-1 revision): colour carries the image, so dots stay close to full cell size
    // and darkness only modulates them within a narrow band. The first build's wide 0..max range
    // made pale covers vanish and dark ones fuse.

    private val maxRadius = { cellPx: Float -> cellPx * 0.5f }

    @Test
    fun `dot radius band is narrow and sits close to full size`() {
        assertThat(DOT_RADIUS_MIN_FRACTION).isLessThan(DOT_RADIUS_MAX_FRACTION)
        assertThat(DOT_RADIUS_MAX_FRACTION).isAtMost(1f)
        // "Nearly constant": the palest dot is still at least 80% of the boldest.
        assertThat(DOT_RADIUS_MIN_FRACTION).isAtLeast(0.8f)
    }

    @Test
    fun `halftoneRadius for black is the top of the band`() {
        val cellPx = 10f
        assertThat(halftoneRadius(luminance = 0f, cellPx = cellPx))
            .isWithin(0.001f).of(maxRadius(cellPx) * DOT_RADIUS_MAX_FRACTION)
    }

    @Test
    fun `halftoneRadius for white is the bottom of the band and not zero`() {
        // Pale covers stay visible because even the lightest dot is big.
        val cellPx = 10f
        val radius = halftoneRadius(luminance = 1f, cellPx = cellPx)
        assertThat(radius).isWithin(0.001f).of(maxRadius(cellPx) * DOT_RADIUS_MIN_FRACTION)
        assertThat(radius).isAtLeast(maxRadius(cellPx) * 0.8f)
    }

    @Test
    fun `halftoneRadius stays inside the band for every luminance`() {
        val cellPx = 6f
        for (i in 0..100) {
            val radius = halftoneRadius(i / 100f, cellPx)
            assertThat(radius).isAtLeast(maxRadius(cellPx) * DOT_RADIUS_MIN_FRACTION - 0.0001f)
            assertThat(radius).isAtMost(maxRadius(cellPx) * DOT_RADIUS_MAX_FRACTION + 0.0001f)
        }
    }

    @Test
    fun `halftoneRadius is strictly decreasing in luminance so dark is slightly bigger`() {
        val radii = listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f).map { halftoneRadius(it, cellPx = 5f) }
        for (i in 1 until radii.size) assertThat(radii[i]).isLessThan(radii[i - 1])
    }

    @Test
    fun `halftoneRadius never lets neighbouring dots overlap`() {
        val cellPx = 8f
        for (lum in listOf(0f, 0.05f, 0.5f, 1f)) {
            // Adjacent dot centres are cellPx apart; the radii sum must not exceed that.
            assertThat(halftoneRadius(lum, cellPx) * 2f).isAtMost(cellPx)
        }
    }

    @Test
    fun `halftoneRadius scales linearly with cellPx`() {
        assertThat(halftoneRadius(0.5f, cellPx = 10f)).isWithin(0.001f).of(halftoneRadius(0.5f, cellPx = 5f) * 2f)
    }

    @Test
    fun `halftoneRadius clamps out-of-range luminance to 0_1`() {
        val cellPx = 5f
        assertThat(halftoneRadius(-0.5f, cellPx)).isWithin(0.001f).of(halftoneRadius(0f, cellPx))
        assertThat(halftoneRadius(1.5f, cellPx)).isWithin(0.001f).of(halftoneRadius(1f, cellPx))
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

    private fun key(cellPx: Float = 5f, paper: Int = 0xFFFFFFFF.toInt(), shape: Int = 0) =
        halftoneCacheKey(cellPx = cellPx, paperArgb = paper, shapeIndex = shape)

    @Test
    fun `halftoneCacheKey is identical for identical parameters`() {
        assertThat(key()).isEqualTo(key())
    }

    @Test
    fun `halftoneCacheKey differs when cellPx changes`() {
        assertThat(key(cellPx = 5f)).isNotEqualTo(key(cellPx = 5.5f))
    }

    @Test
    fun `halftoneCacheKey differs when paperArgb changes`() {
        assertThat(key(paper = 0xFFFFFFFF.toInt())).isNotEqualTo(key(paper = 0xFFEEEEEE.toInt()))
    }

    @Test
    fun `halftoneCacheKey differs when shapeIndex changes`() {
        // The torn shape is baked into the bitmap, so two shapes must never share a cache entry.
        assertThat(key(shape = 0)).isNotEqualTo(key(shape = 1))
    }

    @Test
    fun `halftoneCacheKey covers the dot band and the style version`() {
        // The band and the algorithm change every pixel of the output without changing any call
        // parameter, so they have to be in the key or a cached older-style bitmap would be served.
        // Constants can't vary at runtime, so assert the key text carries them: editing the band
        // or bumping the version then changes every key.
        val k = key()
        assertThat(k).contains("v$HALFTONE_STYLE_VERSION")
        assertThat(k).contains("band=$DOT_RADIUS_MIN_FRACTION..$DOT_RADIUS_MAX_FRACTION")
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
