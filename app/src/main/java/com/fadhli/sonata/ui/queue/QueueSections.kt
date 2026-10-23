package com.fadhli.sonata.ui.queue

import com.fadhli.sonata.playback.QueueItem

/**
 * True when [currentIndex] points at a real row of a queue of [queueSize]
 * items, so the NOW PLAYING section has a row to show.
 */
internal fun hasCurrentRow(queueSize: Int, currentIndex: Int): Boolean = currentIndex in 0 until queueSize

/**
 * How many rows the UP NEXT section has: the queue items after the current one
 * (the whole queue when nothing is current, i.e. [currentIndex] is -1).
 */
internal fun upNextCount(queueSize: Int, currentIndex: Int): Int =
    (queueSize - (currentIndex.coerceAtLeast(-1) + 1)).coerceAtLeast(0)

/**
 * The real queue index (the index the view model and the playback controller
 * expect) of the UP NEXT row at [position] (0 is the first row under the
 * label). The section is the queue with the current item and everything
 * before it cut off, so this is [currentIndex] + 1 + [position]; with nothing
 * current ([currentIndex] -1) it is [position] itself.
 */
internal fun upNextQueueIndex(position: Int, currentIndex: Int): Int =
    currentIndex.coerceAtLeast(-1) + 1 + position

/** UP NEXT shows at most this many rows; the rest are summarised as a "+N more" line. */
internal const val UP_NEXT_DISPLAY_CAP = 20

/** HISTORY shows at most this many rows (the controller keeps up to 50). */
internal const val HISTORY_DISPLAY_CAP = 20

/** The HISTORY box is as tall as this many rows; older ones scroll. */
internal const val HISTORY_VISIBLE_ROWS = 5

/**
 * The HISTORY rows in display order: the newest [cap] of [history] (which is most recent first),
 * flipped to oldest first so the newest sits right above NOW PLAYING.
 */
internal fun historyDisplayOrder(history: List<QueueItem>, cap: Int = HISTORY_DISPLAY_CAP): List<QueueItem> =
    history.take(cap).asReversed()

/** How many UP NEXT rows are actually drawn: [upNextCount] capped at [cap]. */
internal fun displayedUpNextCount(queueSize: Int, currentIndex: Int, cap: Int = UP_NEXT_DISPLAY_CAP): Int =
    upNextCount(queueSize, currentIndex).coerceAtMost(cap)

/** How many UP NEXT rows the cap hides (drives the "+N more" line; 0 means no line). */
internal fun hiddenUpNextCount(queueSize: Int, currentIndex: Int, cap: Int = UP_NEXT_DISPLAY_CAP): Int =
    upNextCount(queueSize, currentIndex) - displayedUpNextCount(queueSize, currentIndex, cap)
