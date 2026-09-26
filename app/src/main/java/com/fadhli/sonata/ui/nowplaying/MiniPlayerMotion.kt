package com.fadhli.sonata.ui.nowplaying

internal enum class SwipeAction { NONE, SKIP_NEXT, SKIP_PREVIOUS }

/**
 * What a finished horizontal drag of [totalDragPx] (negative = finger moved left) means: a left swipe of at
 * least [thresholdPx] skips to the next track, a right swipe the previous one, anything shorter is nothing.
 */
internal fun swipeAction(totalDragPx: Float, thresholdPx: Float): SwipeAction = when {
    totalDragPx <= -thresholdPx -> SwipeAction.SKIP_NEXT
    totalDragPx >= thresholdPx -> SwipeAction.SKIP_PREVIOUS
    else -> SwipeAction.NONE
}
