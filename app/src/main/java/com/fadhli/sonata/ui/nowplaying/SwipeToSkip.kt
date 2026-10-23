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
 *
 * [onDragProgress] reports the running drag total while the finger moves and [onRelease] the [swipeAction] decided
 * on release (after the skip callback fired), so a caller can make something follow the finger without a second
 * threshold rule.
 */
@Composable
internal fun Modifier.swipeToSkip(
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    threshold: Dp = SWIPE_SKIP_THRESHOLD,
    onDragProgress: (totalPx: Float) -> Unit = {},
    onRelease: (SwipeAction) -> Unit = {},
): Modifier {
    val currentProgress by rememberUpdatedState(onDragProgress)
    val currentRelease by rememberUpdatedState(onRelease)
    val currentNext by rememberUpdatedState(onSkipNext)
    val currentPrevious by rememberUpdatedState(onSkipPrevious)
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    return pointerInput(thresholdPx) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { _, dragAmount ->
                total += dragAmount
                currentProgress(total)
            },
            onDragEnd = {
                val action = swipeAction(total, thresholdPx)
                when (action) {
                    SwipeAction.SKIP_NEXT -> currentNext()
                    SwipeAction.SKIP_PREVIOUS -> currentPrevious()
                    SwipeAction.NONE -> Unit
                }
                total = 0f
                currentRelease(action)
            },
            onDragCancel = {
                total = 0f
                currentRelease(SwipeAction.NONE)
            },
        )
    }
}
