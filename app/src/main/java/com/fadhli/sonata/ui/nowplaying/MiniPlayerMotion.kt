package com.fadhli.sonata.ui.nowplaying

/** Which way the wave wipes on a track change. */
internal enum class WipeDirection { FORWARD, BACKWARD }

/**
 * FORWARD when the queue position went up (or is unknown or unchanged), BACKWARD when it went down: skip next
 * wipes right and skip previous the mirror. Decided from the position, not from which control caused the change.
 * With [repeatAll] on and 3 or more tracks in a queue of [queueSize], the wrap-arounds keep their direction.
 *
 * STUB (contract only, recovered from e1b8088, the red stub before the c240f57 fix): the repeat-all wrap rule is
 * NOT implemented yet, so the wrap tests in MiniPlayerMotionTest fail until it is.
 */
internal fun wipeDirection(
    previousIndex: Int,
    newIndex: Int,
    queueSize: Int = 0,
    repeatAll: Boolean = false,
): WipeDirection =
    if (previousIndex >= 0 && newIndex in 0 until previousIndex) WipeDirection.BACKWARD else WipeDirection.FORWARD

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
