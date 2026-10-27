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
    // i66-b STUB (contract, not final logic): reset must also clear minRating. It currently keeps the
    // draft's minRating, so the reset tests fail for the right reason.
    // TODO(i66-b): reset to SortFilterDraft() so minRating goes back to null.
    fun reset(): SortFilterDraft = copy(
        sortOrder = SortOrder.TITLE,
        direction = SortDirection.DEFAULT,
        favoritesOnly = false,
    )

    /** True when [reset] would change something. */
    fun isModified(): Boolean = this != SortFilterDraft()
}
