package com.fadhli.sonata.ui.library

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Edge length of an album tile when [columns] tiles share [availableWidth] with [sidePadding] on
 * both outer edges and [gap] between neighbouring tiles. Never negative, so a very narrow
 * layout degrades to empty tiles rather than a crash.
 *
 * @throws IllegalArgumentException if [columns] < 1
 */
internal fun albumTileSize(availableWidth: Dp, sidePadding: Dp, gap: Dp, columns: Int = 2): Dp {
    require(columns >= 1) { "columns must be >= 1" }
    return ((availableWidth - sidePadding * 2 - gap * (columns - 1)) / columns).coerceAtLeast(0.dp)
}
