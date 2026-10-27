package com.fadhli.sonata.ui.library

/**
 * The Sort & Filter sheet's in-progress choices. Nothing is written until `apply`; `reset` puts the
 * draft back to the library's defaults (title, default direction, favorites filter off, no minimum rating)
 * without closing.
 *
 * [minRating] is the "minimum rating" filter: null means off (every track), 1 to 5 means only tracks rated
 * that many stars or more (i66-b).
 */
internal data class SortFilterDraft(
    val sortOrder: SortOrder = SortOrder.TITLE,
    val direction: SortDirection = SortDirection.DEFAULT,
    val favoritesOnly: Boolean = false,
    val minRating: Int? = null,
) {
    fun reset(): SortFilterDraft = SortFilterDraft()

    /** True when [reset] would change something. */
    fun isModified(): Boolean = this != SortFilterDraft()
}
