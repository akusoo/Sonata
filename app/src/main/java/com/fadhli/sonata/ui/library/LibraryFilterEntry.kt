package com.fadhli.sonata.ui.library

import androidx.annotation.StringRes
import com.fadhli.sonata.R

/**
 * Determines whether to show the sort/filter entry line (showing current sort field
 * and direction, and/or favorites-only status). The line is shown when anything
 * non-default is active: favoritesOnly is true, minRating is set (i66-b), sortOrder is
 * not TITLE, or sortDirection is not DEFAULT.
 */
internal fun showEntryLine(
    favoritesOnly: Boolean,
    sortOrder: SortOrder,
    sortDirection: SortDirection,
    minRating: Int?,
): Boolean =
    favoritesOnly || minRating != null || sortOrder != SortOrder.TITLE || sortDirection != SortDirection.DEFAULT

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
internal fun sortIndicatorSpec(sortOrder: SortOrder, direction: SortDirection): SortIndicatorSpec {
    val reversed = direction == SortDirection.REVERSED
    return when (sortOrder) {
        SortOrder.TITLE -> SortIndicatorSpec(
            R.string.sort_indicator_field_title,
            if (reversed) R.string.sort_indicator_dir_za else R.string.sort_indicator_dir_az,
        )
        SortOrder.ARTIST -> SortIndicatorSpec(
            R.string.sort_indicator_field_artist,
            if (reversed) R.string.sort_indicator_dir_za else R.string.sort_indicator_dir_az,
        )
        SortOrder.ALBUM -> SortIndicatorSpec(
            R.string.sort_indicator_field_album,
            if (reversed) R.string.sort_indicator_dir_za else R.string.sort_indicator_dir_az,
        )
        // DATE_ADDED's natural order is newest first.
        SortOrder.DATE_ADDED -> SortIndicatorSpec(
            R.string.sort_indicator_field_date_added,
            if (reversed) R.string.sort_indicator_dir_oldest else R.string.sort_indicator_dir_newest,
        )
        SortOrder.DURATION -> SortIndicatorSpec(
            R.string.sort_indicator_field_duration,
            if (reversed) R.string.sort_indicator_dir_longest else R.string.sort_indicator_dir_shortest,
        )
        // Rated tracks come highest first; reversed is lowest first (unrated tracks stay last either way).
        SortOrder.RATING -> SortIndicatorSpec(
            R.string.sort_indicator_field_rating,
            if (reversed) R.string.sort_indicator_dir_lowest else R.string.sort_indicator_dir_highest,
        )
    }
}
