package com.fadhli.sonata.ui.collection

/**
 * The automatic collections (i53-a), each a full page reached from the Lists screen's "auto" section.
 *
 * [routeKey] is the `{kind}` segment of the `autoCollection/{kind}` route. A new collection is one more value here
 * plus a selection function. NEVER_PLAYED is not declared yet: it arrives with i53-b, which needs a listening
 * history (issue #52).
 *
 * STUB (i53-a contract): the title string res and empty-state copy are added with the UI side.
 */
enum class AutoCollection(val routeKey: String) {
    RECENTLY_ADDED("recentlyAdded"),
    MOST_PLAYED("mostPlayed"),
}
