package com.fadhli.sonata.ui.library

import com.fadhli.sonata.data.model.Track

/**
 * CONTRACT STUB (i57 tests-first). The real body and the composable come with the UI slice.
 *
 * The "on this day" strip is hidden when there is nothing to show, and while the favorites-only filter or a minimum
 * rating is on, for the same reason as [showsMostPlayedRow]: the strip is not filtered, so showing it would
 * contradict the filter.
 */
internal fun showsOnThisDayRow(onThisDay: List<Track>, favoritesOnly: Boolean, minRating: Int?): Boolean =
    TODO("i57: showsOnThisDayRow is a contract stub")
