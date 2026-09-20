package com.fadhli.sonata.ui.common

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [cellSizeForTile] keeps the row tiles' dot pitch (a cell every ~4.5dp on a
 * 48dp tile, ~10.7 dots across) at any other tile size, so a bigger tile is
 * the same print rather than a finer one.
 */
class CellSizeForTileTest {

    @Test
    fun `the reference tile size gets the reference cell`() {
        assertThat(cellSizeForTile(ROW_ART_TILE)).isEqualTo(ROW_ART_CELL)
    }

    @Test
    fun `cell scales linearly with tile size`() {
        assertThat(cellSizeForTile(96.dp).value).isWithin(0.001f).of(ROW_ART_CELL.value * 2f)
        assertThat(cellSizeForTile(24.dp).value).isWithin(0.001f).of(ROW_ART_CELL.value / 2f)
    }

    @Test
    fun `dots across a tile stay the same at any size`() {
        val tile = 112.dp
        val acrossRow = ROW_ART_TILE.value / ROW_ART_CELL.value
        val acrossTile = tile.value / cellSizeForTile(tile).value
        assertThat(acrossTile).isWithin(0.001f).of(acrossRow)
    }
}
