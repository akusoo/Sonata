package com.fadhli.sonata.ui.nowplaying

import kotlin.math.PI
import kotlin.math.cos

/** Bars in the mini player's traveling-wave EQ. */
internal const val WAVE_BAR_COUNT = 5

/** The wave's resting height as a fraction of the box, and how far it swings either side (0.15 to 0.95). */
internal const val WAVE_REST = 0.55f
internal const val WAVE_SWING = 0.4f

/**
 * Height fraction (0..1 of the wave box) of bar [barIndex] at wave phase [phase] (radians): one shared phase
 * plus a per-bar offset, `[WAVE_REST] + [WAVE_SWING] * cos(phase - (barIndex - centre) * step)` with `step = 2 pi / barCount`,
 * so as [phase] grows the peak travels from the left bars to the right. At phase 0 the middle bar is the peak
 * (the resting silhouette the wave freezes at), and the value repeats every 2 pi.
 */
internal fun waveBarFraction(phase: Float, barIndex: Int, barCount: Int = WAVE_BAR_COUNT): Float {
    val step = (2.0 * PI / barCount).toFloat()
    val centre = (barCount - 1) / 2f
    return WAVE_REST + WAVE_SWING * cos(phase - (barIndex - centre) * step)
}

/** Which way the wave wipes on a track change. */
internal enum class WipeDirection { FORWARD, BACKWARD }

/**
 * FORWARD when the queue position went up (or is unknown or unchanged), BACKWARD when it went down: skip next
 * wipes right and skip previous the mirror. Decided from the position, not from which control caused the change.
 * With [repeatAll] on and 3 or more tracks in a queue of [queueSize], the wrap-arounds keep their direction.
 */
internal fun wipeDirection(
    previousIndex: Int,
    newIndex: Int,
    queueSize: Int = 0,
    repeatAll: Boolean = false,
): WipeDirection {
    // Repeat all wraps: next off the last track lands on 0 (still forward), previous off the first lands on the
    // last (still backward). Only for 3 or more tracks: with two, 1 to 0 is just as likely a plain skip previous.
    if (repeatAll && queueSize >= 3) {
        if (previousIndex == queueSize - 1 && newIndex == 0) return WipeDirection.FORWARD
        if (previousIndex == 0 && newIndex == queueSize - 1) return WipeDirection.BACKWARD
    }
    return if (previousIndex >= 0 && newIndex in 0 until previousIndex) WipeDirection.BACKWARD else WipeDirection.FORWARD
}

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
