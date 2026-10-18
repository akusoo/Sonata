package com.fadhli.sonata.ui.library

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * [albumTileSize] sizes each album tile so the tiles fill their columns:
 * (availableWidth - 2 x sidePadding - gap x (columns - 1)) / columns.
 * Pinned rules: a 390dp screen with 22dp outer margins and a 16dp middle gap
 * gives 165dp tiles; the result is never negative; `columns` below 1 throws.
 */
class AlbumGridMathTest {

    @Test
    fun `390dp screen with 22dp margins and 16dp gap gives 165dp tiles`() {
        assertThat(albumTileSize(390.dp, 22.dp, 16.dp)).isEqualTo(165.dp)
    }

    @Test
    fun `default column count is 2`() {
        assertThat(albumTileSize(390.dp, 22.dp, 16.dp, columns = 2))
            .isEqualTo(albumTileSize(390.dp, 22.dp, 16.dp))
    }

    @Test
    fun `three columns share the width after both gaps`() {
        // (390 - 44 - 2 x 16) / 3 = 314 / 3
        val tile = albumTileSize(390.dp, 22.dp, 16.dp, columns = 3)

        assertThat(tile.value).isWithin(0.01f).of(314f / 3f)
    }

    @Test
    fun `a single column takes the full inner width with no gap`() {
        assertThat(albumTileSize(390.dp, 22.dp, 16.dp, columns = 1)).isEqualTo(346.dp)
    }

    @Test
    fun `zero padding and gap split the width evenly`() {
        assertThat(albumTileSize(300.dp, 0.dp, 0.dp)).isEqualTo(150.dp)
    }

    @Test
    fun `a width narrower than the padding returns zero, not a negative size`() {
        assertThat(albumTileSize(20.dp, 22.dp, 16.dp)).isEqualTo(0.dp)
    }

    @Test
    fun `result is never negative across narrow widths`() {
        for (width in listOf(0, 10, 30, 44, 60, 80)) {
            assertThat(albumTileSize(width.dp, 22.dp, 16.dp).value).isAtLeast(0f)
        }
    }

    @Test
    fun `columns of zero throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) {
            albumTileSize(390.dp, 22.dp, 16.dp, columns = 0)
        }
    }

    @Test
    fun `negative columns throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) {
            albumTileSize(390.dp, 22.dp, 16.dp, columns = -1)
        }
    }
}
