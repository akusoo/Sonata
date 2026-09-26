package com.fadhli.sonata.ui.nowplaying

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far a horizontal drag must travel to count as a skip. Well past the touch slop (about 8dp) that already
 * separates a tap from a drag, so a tap is never read as a swipe; about a fifth of a phone's width, so a
 * deliberate flick clears it without a full-width drag.
 */
internal val SWIPE_SKIP_THRESHOLD = 64.dp

/**
 * Horizontal swipe to skip: a finished drag that ends at least [threshold] to the left calls [onSkipNext], to
 * the right [onSkipPrevious] (see [swipeAction]). Only a horizontal drag is claimed, so taps, vertical scrolls
 * and children that consume their own drags (the scrub line) are unaffected. Not a replacement for the
 * transport buttons: TalkBack users still skip with those.
 */
@Composable
internal fun Modifier.swipeToSkip(
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    threshold: Dp = SWIPE_SKIP_THRESHOLD,
): Modifier {
    val currentNext by rememberUpdatedState(onSkipNext)
    val currentPrevious by rememberUpdatedState(onSkipPrevious)
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    return pointerInput(thresholdPx) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { _, dragAmount -> total += dragAmount },
            onDragEnd = {
                when (swipeAction(total, thresholdPx)) {
                    SwipeAction.SKIP_NEXT -> currentNext()
                    SwipeAction.SKIP_PREVIOUS -> currentPrevious()
                    SwipeAction.NONE -> Unit
                }
                total = 0f
            },
            onDragCancel = { total = 0f },
        )
    }
}
