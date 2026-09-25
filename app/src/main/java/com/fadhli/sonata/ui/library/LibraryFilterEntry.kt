package com.fadhli.sonata.ui.library

import androidx.annotation.StringRes

/**
 * Determines whether to show the sort/filter entry line (showing current sort field
 * and direction, and/or favorites-only status). The line is shown when anything
 * non-default is active: favoritesOnly is true, sortOrder is not TITLE, or
 * sortDirection is not DEFAULT.
 */
internal fun showEntryLine(favoritesOnly: Boolean, sortOrder: SortOrder, sortDirection: SortDirection): Boolean =
    TODO("not implemented")

/**
 * Mapping from (SortOrder, SortDirection) to the string resource IDs that
 * label the sort field and direction in the entry line.
 */
internal data class SortIndicatorSpec(
    @param:StringRes val fieldRes: Int,
    @param:StringRes val directionRes: Int,
)

/**
 * Maps (SortOrder, SortDirection) pairs to resource IDs for the sort indicator line.
 * fieldRes labels the field name (Title, Artist, Album, Date Added, Duration).
 * directionRes labels the direction (A→Z, Z→A, Newest, Oldest, Shortest, Longest).
 */
internal fun sortIndicatorSpec(sortOrder: SortOrder, direction: SortDirection): SortIndicatorSpec =
    TODO("not implemented")
