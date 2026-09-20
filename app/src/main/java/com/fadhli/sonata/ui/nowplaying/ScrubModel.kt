package com.fadhli.sonata.ui.nowplaying

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Pure logic behind [ScrubLine]: position <-> fraction math, tick positions,
 * TalkBack step sizing and the optimistic hold that stops the line snapping
 * back after release. Kept free of composables and Android types (only
 * snapshot state, in [ScrubSession]) so it is unit-tested (`ScrubModelTest`); the drawing and semantics wiring in
 * `ScrubLine.kt` are declarative and checked on the emulator instead.
 */

/**
 * Tick marks under the line: this many equal intervals, so
 * `SCRUB_TICK_INTERVALS + 1` marks including both ends. The mockup only says
 * "fixed intervals", so 10 is an assumption — change it here.
 */
internal const val SCRUB_TICK_INTERVALS = 10

/**
 * How long a released position is held while waiting for the player to report
 * it. A good seek is reported within one event/poll (`PlaybackController`
 * polls every 500 ms while playing and reacts to the seek discontinuity
 * directly); this is several polls of slack so a slow seek isn't cut short,
 * yet short enough that a failed seek can't pin the UI on a stale value.
 */
internal const val SCRUB_HOLD_TIMEOUT_MS = 2_000L

/**
 * How close the player's reported position must get to the held position for
 * the hold to be considered "caught up". Wider than one poll interval so a
 * seek that lands, then plays on for a poll before it is reported, still
 * counts. At ~1 s of a 3-4 minute track it is a couple of dp on the line, so
 * releasing the hold a hair early is invisible.
 */
internal const val SCRUB_CATCH_UP_TOLERANCE_MS = 1_000L

/**
 * Target size of one TalkBack adjustable-gesture step (swipe up/down on the
 * focused scrub line). Matches Media3's default 5 s seek increment.
 */
internal const val SCRUB_STEP_MS = 5_000L

/** True when [durationMs] is a real, positive length that positions can be computed against. */
internal fun isScrubbable(durationMs: Long): Boolean =
    durationMs != C.TIME_UNSET && durationMs > 0L

/** [positionMs] as a 0..1 fraction of [durationMs], clamped; 0 when duration is unknown. */
internal fun positionToFraction(positionMs: Long, durationMs: Long): Float {
    if (!isScrubbable(durationMs)) return 0f
    return (positionMs.coerceIn(0L, durationMs).toDouble() / durationMs).toFloat()
}

/** [fraction] of [durationMs] in milliseconds, clamped to the track; 0 when duration is unknown. */
internal fun fractionToPositionMs(fraction: Float, durationMs: Long): Long {
    if (!isScrubbable(durationMs) || fraction.isNaN()) return 0L
    return (fraction.coerceIn(0f, 1f).toDouble() * durationMs).roundToLong()
}

/** Touch [xPx] along a line [widthPx] wide as a 0..1 fraction; overshoot pins to the ends. */
internal fun xToFraction(xPx: Float, widthPx: Float): Float {
    if (widthPx <= 0f || xPx.isNaN()) return 0f
    return (xPx / widthPx).coerceIn(0f, 1f)
}

/** Tick positions as 0..1 fractions: [intervals] equal intervals, both ends included. */
internal fun tickFractions(intervals: Int = SCRUB_TICK_INTERVALS): List<Float> {
    val count = intervals.coerceAtLeast(1)
    return List(count + 1) { it / count.toFloat() }
}

/**
 * The `steps` value for the scrub line's `ProgressBarRangeInfo`.
 *
 * Compose turns TalkBack's swipe up/down on a progress bar into
 * `setProgress(current ± (max - min) / (steps + 1))`, so `steps` is what sets
 * the step size. Here that is `duration / floor(duration / SCRUB_STEP_MS)`:
 * at least [SCRUB_STEP_MS] and under twice that for any track of 10 s or more
 * (a 3:45 track steps by exactly 5 s, 44 steps). Below 10 s it returns 0,
 * which makes Compose fall back to its own 1/20th increment. 0 too when the
 * duration is unknown.
 */
internal fun scrubSteps(durationMs: Long): Int {
    if (!isScrubbable(durationMs)) return 0
    val increments = durationMs / SCRUB_STEP_MS
    return if (increments < 2L) 0 else (increments - 1L).toInt()
}

/**
 * Turns the position TalkBack asks for through `setProgress` (milliseconds,
 * since the range info is in milliseconds) into a clamped seek position, or
 * null when there is nothing valid to seek to.
 */
internal fun progressTargetToPositionMs(target: Float, durationMs: Long): Long? {
    if (target.isNaN() || !isScrubbable(durationMs)) return null
    return target.toLong().coerceIn(0L, durationMs)
}

/**
 * A released scrub position held until the player's reported position catches
 * up with it (or [expiresAtMs] passes). `PlaybackController.seekTo` is async,
 * so for a moment after release `state.currentPositionMs` still holds the
 * pre-seek value; without the hold the line snaps back to it, then jumps.
 *
 * Time is passed in as `nowMs` (any monotonic clock the caller picks) so the
 * timeout is testable without real delays.
 */
internal data class ScrubHold(val positionMs: Long, val expiresAtMs: Long) {

    /** The player's [statePositionMs] is within tolerance of the held position. */
    fun isCaughtUp(statePositionMs: Long): Boolean =
        abs(statePositionMs - positionMs) <= SCRUB_CATCH_UP_TOLERANCE_MS

    fun isExpired(nowMs: Long): Boolean = nowMs >= expiresAtMs

    /** Still worth showing: neither caught up nor timed out. */
    fun isActive(statePositionMs: Long, nowMs: Long): Boolean =
        !isExpired(nowMs) && !isCaughtUp(statePositionMs)

    fun remainingMs(nowMs: Long): Long = (expiresAtMs - nowMs).coerceAtLeast(0L)

    companion object {
        fun release(positionMs: Long, nowMs: Long): ScrubHold =
            ScrubHold(positionMs, nowMs + SCRUB_HOLD_TIMEOUT_MS)
    }
}

/**
 * The hold if it is still worth keeping, else null. Callers apply this on
 * every player state update and store the result: a hold that has caught up
 * must be dropped for good, because playback then drifts away from the held
 * position and an undropped hold would read as active again.
 */
internal fun ScrubHold?.settle(statePositionMs: Long, nowMs: Long): ScrubHold? =
    this?.takeIf { it.isActive(statePositionMs, nowMs) }

/**
 * Position the scrub line and time label should show: the finger while
 * dragging, else a still-active release hold, else what the player reports.
 */
internal fun resolveDisplayedPositionMs(
    dragPositionMs: Long?,
    hold: ScrubHold?,
    statePositionMs: Long,
    nowMs: Long,
): Long = dragPositionMs
    ?: hold?.takeIf { it.isActive(statePositionMs, nowMs) }?.positionMs
    ?: statePositionMs

/**
 * What a `setProgress` (TalkBack adjustable swipe) should seek to, or null to
 * report "no change" (`setProgress` returns false, which is how TalkBack gets
 * its edge feedback): nothing to seek in, a NaN target, or a target that
 * clamps to where playback already is (swipe back at 0:00, forward at the end
 * - seeking there would restart the track or skip ahead).
 */
internal fun progressSeekOrNull(target: Float, currentPositionMs: Long, durationMs: Long): Long? {
    val seekTo = progressTargetToPositionMs(target, durationMs) ?: return null
    return seekTo.takeIf { it != currentPositionMs.coerceIn(0L, durationMs) }
}

/**
 * The transient drag + release-hold state behind the scrub line, as one plain
 * object so it is unit-tested with an injected clock (`nowMs` arguments)
 * instead of living untested inside a composable. Backed by snapshot state, so
 * composables and effects that read [dragPositionMs] / [hold] observe changes.
 * Create one per track (`remember(trackId)`) so a track change starts clean.
 */
internal class ScrubSession {
    var dragPositionMs: Long? by mutableStateOf(null)
        private set
    var hold: ScrubHold? by mutableStateOf(null)
        private set

    /** The finger moved: preview this position (nothing seeks yet). */
    fun drag(positionMs: Long) {
        dragPositionMs = positionMs
    }

    /** The drag ended without a release (pointer cancel, or the line went unscrubbable). */
    fun cancelDrag() {
        dragPositionMs = null
    }

    /** The finger lifted (or a tap / adjustable swipe committed): end the drag and hold [positionMs]. */
    fun release(positionMs: Long, nowMs: Long) {
        dragPositionMs = null
        hold = ScrubHold.release(positionMs, nowMs)
    }

    /** Apply on every player position update: drops the hold once it caught up or timed out. */
    fun settle(statePositionMs: Long, nowMs: Long) {
        hold = hold.settle(statePositionMs, nowMs)
    }

    /** Time left until the hold times out, or null when there is none. */
    fun holdRemainingMs(nowMs: Long): Long? = hold?.remainingMs(nowMs)

    fun displayedPositionMs(statePositionMs: Long, nowMs: Long): Long =
        resolveDisplayedPositionMs(dragPositionMs, hold, statePositionMs, nowMs)
}
