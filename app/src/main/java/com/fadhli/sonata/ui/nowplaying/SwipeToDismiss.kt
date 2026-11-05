package com.fadhli.sonata.ui.nowplaying

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/** Never rubber-bands above rest: upward drags clamp to 0. */
internal fun clampDismissDrag(totalPx: Float): Float = totalPx.coerceAtLeast(0f)

/**
 * Whether a finished downward drag closes the screen: dragged at least [thresholdPx], or a downward fling of at
 * least [flingVelocityPx] per second that has moved down at all. Upward or zero drags never dismiss.
 */
internal fun shouldDismiss(
    dragPx: Float,
    velocityPxPerSec: Float,
    thresholdPx: Float,
    flingVelocityPx: Float,
): Boolean = dragPx > 0f && (dragPx >= thresholdPx || velocityPxPerSec >= flingVelocityPx)

/** About a quarter of the screen height, but never less than [minPx] so short screens still need a real drag. */
internal fun dismissThresholdPx(heightPx: Float, minPx: Float): Float = maxOf(heightPx / 4f, minPx)

/** Lower bound of the drag distance (dp) and the fling speed (dp/s) that count as a deliberate swipe down. */
internal val DISMISS_MIN_DISTANCE = 120.dp
internal val DISMISS_FLING_VELOCITY = 800.dp

/**
 * Takes the downward scroll that the inner `verticalScroll` did not use (it is already at the top) and turns it
 * into a screen drag. The child scrolls first, so a drag only moves the screen once the content is at rest.
 * Upward movement first unwinds an existing drag. Horizontal-only drags never reach here (delta.y == 0).
 */
internal class DismissNestedScroll(
    private val onDrag: (deltaPx: Float) -> Float,
    private val currentDrag: () -> Float,
    private val onRelease: (velocityPxPerSec: Float) -> Unit,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Unwind an active drag before the child scrolls up.
        if (available.y < 0f && currentDrag() > 0f) return Offset(0f, onDrag(available.y))
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y > 0f && source == NestedScrollSource.UserInput) return Offset(0f, onDrag(available.y))
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (currentDrag() > 0f) {
            onRelease(available.y)
            return available
        }
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (currentDrag() > 0f) onRelease(available.y)
        return Velocity.Zero
    }
}
