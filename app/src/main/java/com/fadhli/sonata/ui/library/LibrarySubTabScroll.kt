package com.fadhli.sonata.ui.library

/**
 * Where the sub-tab row's horizontal scroll should go so the selected tab is fully on screen (after a
 * programmatic select; a tap on a visible tab never needs it). All values are px in the row's content
 * coordinates.
 *
 * - Cut off on the left: [tabStart], so the tab's left edge sits at the viewport's left edge.
 * - Already fully visible: [currentScroll], nothing moves.
 * - Cut off on the right, tab fits the viewport: its end at the viewport's right edge.
 * - Cut off on the right, tab wider than the viewport: nothing moves while its start is on screen, otherwise
 *   its start is brought to the left edge (a wide tab is read from its start).
 * - Result clamped to 0..[maxScroll]. [viewportWidth] 0 (not measured yet) keeps [currentScroll]; a row that
 *   fits has [maxScroll] 0 and never moves.
 */
internal fun subTabRevealScroll(
    tabStart: Int,
    tabEnd: Int,
    currentScroll: Int,
    viewportWidth: Int,
    maxScroll: Int,
): Int {
    if (viewportWidth <= 0) return currentScroll
    val visibleEnd = currentScroll + viewportWidth
    val target = when {
        tabStart < currentScroll -> tabStart
        tabEnd <= visibleEnd -> currentScroll
        tabEnd - tabStart > viewportWidth -> if (tabStart < visibleEnd) currentScroll else tabStart
        else -> tabEnd - viewportWidth
    }
    return target.coerceIn(0, maxOf(0, maxScroll))
}
