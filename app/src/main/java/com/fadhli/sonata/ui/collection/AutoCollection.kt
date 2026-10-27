package com.fadhli.sonata.ui.collection

import androidx.annotation.StringRes
import com.fadhli.sonata.R

/**
 * The automatic collections (i53-a), each a full page reached from the Lists screen's "auto" section.
 *
 * [routeKey] is the `{kind}` segment of the `autoCollection/{kind}` route. [titleRes] is the page title and the
 * Lists row name; [emptyTitleRes] and [emptyBodyRes] are the page's EmptyState copy. A new collection is one more
 * value here plus a selection function. NEVER_PLAYED (i53-b) needs the listening history from issue #52 and is listed
 * second, between "recently added" and "most played", which is the Lists row order.
 */
enum class AutoCollection(
    val routeKey: String,
    @StringRes val titleRes: Int,
    @StringRes val emptyTitleRes: Int,
    @StringRes val emptyBodyRes: Int,
) {
    RECENTLY_ADDED(
        routeKey = "recentlyAdded",
        titleRes = R.string.auto_collection_recently_added,
        emptyTitleRes = R.string.auto_collection_recently_added_empty_title,
        emptyBodyRes = R.string.auto_collection_recently_added_empty_body,
    ),
    NEVER_PLAYED(
        routeKey = "neverPlayed",
        titleRes = R.string.auto_collection_never_played,
        emptyTitleRes = R.string.auto_collection_never_played_empty_title,
        emptyBodyRes = R.string.auto_collection_never_played_empty_body,
    ),
    MOST_PLAYED(
        routeKey = "mostPlayed",
        titleRes = R.string.auto_collection_most_played,
        emptyTitleRes = R.string.auto_collection_most_played_empty_title,
        emptyBodyRes = R.string.auto_collection_most_played_empty_body,
    ),
    ;

    companion object {
        /** The kind for a route's `{kind}` segment, or null for a missing or unknown one. */
        fun fromRouteKey(routeKey: String?): AutoCollection? = entries.firstOrNull { it.routeKey == routeKey }
    }
}
