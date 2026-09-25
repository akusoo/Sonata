package com.fadhli.sonata.ui.common

/**
 * Determines whether a dashed divider should be drawn after the row at the
 * given index. A divider is drawn between all rows, but never after the last one.
 *
 * @param index the row's 0-indexed position
 * @param itemCount the total number of rows
 * @return true if a divider should be drawn after this row, false otherwise
 *   (including for out-of-range indices, empty lists, and the last row)
 */
internal fun showsDividerAfter(index: Int, itemCount: Int): Boolean =
    index in 0 until itemCount - 1
