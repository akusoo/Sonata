package com.fadhli.sonata.ui.library

/**
 * The Sort & Filter sheet's in-progress choices. Nothing is written until `apply`; `reset` puts the
 * draft back to the library's defaults (title, default direction, favorites filter off) without closing.
 */
internal data class SortFilterDraft(
    val sortOrder: SortOrder = SortOrder.TITLE,
    val direction: SortDirection = SortDirection.DEFAULT,
    val favoritesOnly: Boolean = false,
) {
    fun reset(): SortFilterDraft = TODO("3c-3: not implemented yet")

    /** True when [reset] would change something. */
    fun isModified(): Boolean = TODO("3c-3: not implemented yet")
}
