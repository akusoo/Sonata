package com.fadhli.sonata.ui.library

/**
 * Determines whether a tile at the given index in a grid belongs to the
 * right-hand column.
 *
 * In a grid filled row-by-row with [columns] columns per row:
 * - With columns=2: indices 1, 3, 5, 7... are right-column tiles
 * - With columns=3: indices 2, 5, 8, 11... are right-column tiles
 * - With columns=1: no tile can be "right" (only one column exists), returns false
 *
 * @param index the tile's 0-indexed position. Must be >= 0.
 * @param columns the number of columns in the grid. Must be >= 1.
 * @throws IllegalArgumentException if [index] < 0 or [columns] < 1
 */
internal fun isRightColumnTile(index: Int, columns: Int = 2): Boolean {
    require(columns >= 1) { "columns must be >= 1" }
    require(index >= 0) { "index must be >= 0" }
    // With a single column every tile is also the left one, so none is "right".
    return columns > 1 && index % columns == columns - 1
}
