package com.fadhli.sonata.ui.nowplaying

import androidx.media3.common.C
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers the pure logic behind the custom scrub line ([ScrubLine]): position
 * <-> fraction math, clamping, tick positions, TalkBack step sizing, and the
 * optimistic hold that stops the line snapping back to the pre-seek position
 * after release. The drawing and the semantics wiring are declarative and are
 * checked on the emulator instead (see the 3b-4 roadmap entry).
 *
 * The hold takes its clock as a plain `nowMs` argument, so its timeout is
 * exercised here by passing numbers — no real delays.
 */
class ScrubModelTest {

    private val duration = 225_000L // 3:45

    // --- scrubbable -------------------------------------------------------

    @Test
    fun `known positive duration is scrubbable`() {
        assertThat(isScrubbable(duration)).isTrue()
    }

    @Test
    fun `unset duration is not scrubbable`() {
        assertThat(isScrubbable(C.TIME_UNSET)).isFalse()
    }

    @Test
    fun `zero and negative durations are not scrubbable`() {
        assertThat(isScrubbable(0L)).isFalse()
        assertThat(isScrubbable(-5L)).isFalse()
    }

    // --- position -> fraction ---------------------------------------------

    @Test
    fun `position maps to its fraction of the duration`() {
        assertThat(positionToFraction(0L, duration)).isEqualTo(0f)
        assertThat(positionToFraction(112_500L, duration)).isWithin(1e-6f).of(0.5f)
        assertThat(positionToFraction(duration, duration)).isEqualTo(1f)
    }

    @Test
    fun `position past the end or before the start is clamped into 0 to 1`() {
        assertThat(positionToFraction(duration + 10_000L, duration)).isEqualTo(1f)
        assertThat(positionToFraction(-1_000L, duration)).isEqualTo(0f)
    }

    @Test
    fun `fraction is 0 when duration is unknown so there is no bogus position math`() {
        assertThat(positionToFraction(30_000L, C.TIME_UNSET)).isEqualTo(0f)
        assertThat(positionToFraction(30_000L, 0L)).isEqualTo(0f)
    }

    // --- fraction -> position ---------------------------------------------

    @Test
    fun `fraction maps to milliseconds of the duration`() {
        assertThat(fractionToPositionMs(0f, duration)).isEqualTo(0L)
        assertThat(fractionToPositionMs(0.5f, duration)).isEqualTo(112_500L)
        assertThat(fractionToPositionMs(1f, duration)).isEqualTo(duration)
    }

    @Test
    fun `fraction outside 0 to 1 is clamped`() {
        assertThat(fractionToPositionMs(-0.3f, duration)).isEqualTo(0L)
        assertThat(fractionToPositionMs(1.7f, duration)).isEqualTo(duration)
    }

    @Test
    fun `NaN fraction becomes 0 rather than a garbage position`() {
        assertThat(fractionToPositionMs(Float.NaN, duration)).isEqualTo(0L)
    }

    @Test
    fun `fraction to position is 0 when duration is unknown`() {
        assertThat(fractionToPositionMs(0.5f, C.TIME_UNSET)).isEqualTo(0L)
        assertThat(fractionToPositionMs(0.5f, 0L)).isEqualTo(0L)
    }

    @Test
    fun `fraction and position round trip within a millisecond`() {
        for (position in listOf(0L, 1L, 999L, 61_234L, 224_999L, duration)) {
            val back = fractionToPositionMs(positionToFraction(position, duration), duration)
            assertThat(back).isIn(position - 1..position + 1)
        }
    }

    // --- touch x -> fraction ----------------------------------------------

    @Test
    fun `touch x maps linearly across the line width`() {
        assertThat(xToFraction(0f, 400f)).isEqualTo(0f)
        assertThat(xToFraction(100f, 400f)).isEqualTo(0.25f)
        assertThat(xToFraction(400f, 400f)).isEqualTo(1f)
    }

    @Test
    fun `touch x outside the line is clamped so an overshooting drag pins to the ends`() {
        assertThat(xToFraction(-50f, 400f)).isEqualTo(0f)
        assertThat(xToFraction(900f, 400f)).isEqualTo(1f)
    }

    @Test
    fun `zero width line gives fraction 0 instead of dividing by zero`() {
        assertThat(xToFraction(10f, 0f)).isEqualTo(0f)
    }

    // --- ticks --------------------------------------------------------------

    @Test
    fun `default ticks are 10 equal intervals so 11 marks including both ends`() {
        val ticks = tickFractions()
        assertThat(SCRUB_TICK_INTERVALS).isEqualTo(10)
        assertThat(ticks).hasSize(SCRUB_TICK_INTERVALS + 1)
        assertThat(ticks.first()).isEqualTo(0f)
        assertThat(ticks.last()).isEqualTo(1f)
    }

    @Test
    fun `ticks are evenly spaced and strictly increasing`() {
        val ticks = tickFractions(4)
        assertThat(ticks).containsExactly(0f, 0.25f, 0.5f, 0.75f, 1f).inOrder()
    }

    @Test
    fun `fewer than one interval still yields the two end ticks`() {
        assertThat(tickFractions(0)).containsExactly(0f, 1f).inOrder()
        assertThat(tickFractions(-3)).containsExactly(0f, 1f).inOrder()
    }

    // --- TalkBack step sizing ----------------------------------------------

    @Test
    fun `accessibility step is about five seconds for a normal track`() {
        // 225 s / 5 s = 45 increments -> 44 steps (Compose divides the range
        // by steps + 1 for each adjustable swipe).
        assertThat(scrubSteps(duration)).isEqualTo(44)
    }

    @Test
    fun `effective step stays at or above five seconds and under ten for any track of ten seconds or more`() {
        for (durationMs in 10_000L..600_000L step 997L) {
            val increment = durationMs.toDouble() / (scrubSteps(durationMs) + 1)
            assertThat(increment).isAtLeast(SCRUB_STEP_MS.toDouble())
            assertThat(increment).isLessThan(2.0 * SCRUB_STEP_MS)
        }
    }

    @Test
    fun `tracks shorter than two steps report no explicit steps`() {
        // Compose falls back to its own 1/20th increment when steps is 0.
        assertThat(scrubSteps(9_999L)).isEqualTo(0)
        assertThat(scrubSteps(1_000L)).isEqualTo(0)
    }

    @Test
    fun `unknown or empty duration has no steps`() {
        assertThat(scrubSteps(C.TIME_UNSET)).isEqualTo(0)
        assertThat(scrubSteps(0L)).isEqualTo(0)
    }

    // --- setProgress target -----------------------------------------------

    @Test
    fun `progress target in milliseconds is accepted as is`() {
        assertThat(progressTargetToPositionMs(60_000f, duration)).isEqualTo(60_000L)
    }

    @Test
    fun `progress target is clamped into the track`() {
        assertThat(progressTargetToPositionMs(-500f, duration)).isEqualTo(0L)
        assertThat(progressTargetToPositionMs(duration + 9_000f, duration)).isEqualTo(duration)
    }

    @Test
    fun `progress target is rejected when there is nothing to seek in`() {
        assertThat(progressTargetToPositionMs(1_000f, C.TIME_UNSET)).isNull()
        assertThat(progressTargetToPositionMs(1_000f, 0L)).isNull()
    }

    @Test
    fun `NaN progress target is rejected`() {
        assertThat(progressTargetToPositionMs(Float.NaN, duration)).isNull()
    }

    // --- optimistic release hold -------------------------------------------

    @Test
    fun `hold released now expires after the timeout`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 5_000L)
        assertThat(hold.positionMs).isEqualTo(100_000L)
        assertThat(hold.isExpired(5_000L)).isFalse()
        assertThat(hold.isExpired(5_000L + SCRUB_HOLD_TIMEOUT_MS - 1)).isFalse()
        assertThat(hold.isExpired(5_000L + SCRUB_HOLD_TIMEOUT_MS)).isTrue()
    }

    @Test
    fun `remaining time counts down to zero and never goes negative`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 5_000L)
        assertThat(hold.remainingMs(5_000L)).isEqualTo(SCRUB_HOLD_TIMEOUT_MS)
        assertThat(hold.remainingMs(5_500L)).isEqualTo(SCRUB_HOLD_TIMEOUT_MS - 500L)
        assertThat(hold.remainingMs(5_000L + SCRUB_HOLD_TIMEOUT_MS + 700L)).isEqualTo(0L)
    }

    @Test
    fun `hold is caught up once state is within the tolerance of the held position`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.isCaughtUp(100_000L)).isTrue()
        assertThat(hold.isCaughtUp(100_000L + SCRUB_CATCH_UP_TOLERANCE_MS)).isTrue()
        assertThat(hold.isCaughtUp(100_000L - SCRUB_CATCH_UP_TOLERANCE_MS)).isTrue()
        assertThat(hold.isCaughtUp(100_000L + SCRUB_CATCH_UP_TOLERANCE_MS + 1)).isFalse()
        assertThat(hold.isCaughtUp(100_000L - SCRUB_CATCH_UP_TOLERANCE_MS - 1)).isFalse()
    }

    @Test
    fun `hold is active while state still shows the stale pre-seek position`() {
        // The snap-back case: released at 100 s, state is still at 20 s.
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.isActive(statePositionMs = 20_000L, nowMs = 100L)).isTrue()
    }

    @Test
    fun `hold stops being active once state catches up`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.isActive(statePositionMs = 100_200L, nowMs = 100L)).isFalse()
    }

    @Test
    fun `hold stops being active at the timeout even if state never catches up`() {
        // A failed seek: state stays on the old position forever. The UI must
        // fall back to it instead of pinning the released value.
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.isActive(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS - 1)).isTrue()
        assertThat(hold.isActive(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS)).isFalse()
    }

    @Test
    fun `timeout is comfortably longer than the position poll interval`() {
        // PlaybackController polls every 500 ms while playing; a hold shorter
        // than a couple of polls could expire before a good seek is reported.
        assertThat(SCRUB_HOLD_TIMEOUT_MS).isAtLeast(4 * 500L)
    }

    @Test
    fun `settle keeps a hold that is still active`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.settle(statePositionMs = 20_000L, nowMs = 100L)).isEqualTo(hold)
    }

    @Test
    fun `settle drops a hold that caught up`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.settle(statePositionMs = 100_300L, nowMs = 100L)).isNull()
    }

    @Test
    fun `settle drops a hold that timed out`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.settle(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS)).isNull()
    }

    @Test
    fun `settle of no hold stays no hold`() {
        val none: ScrubHold? = null
        assertThat(none.settle(statePositionMs = 20_000L, nowMs = 0L)).isNull()
    }

    @Test
    fun `a caught up hold must be dropped because playback drifting away would revive it`() {
        // Why the caller settles on every state update instead of only
        // resolving: caught up at 100.2 s, then playing on to 101.7 s is more
        // than the tolerance from the held 100 s, so an undropped hold would
        // read as active again and yank the line back to 100 s.
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(hold.isActive(statePositionMs = 100_200L, nowMs = 100L)).isFalse()
        assertThat(hold.isActive(statePositionMs = 101_700L, nowMs = 600L)).isTrue() // the trap
        assertThat(hold.settle(statePositionMs = 100_200L, nowMs = 100L)).isNull() // so it is dropped first
    }

    // --- displayed position ---------------------------------------------------

    @Test
    fun `dragging wins over everything`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(
            resolveDisplayedPositionMs(
                dragPositionMs = 42_000L,
                hold = hold,
                statePositionMs = 20_000L,
                nowMs = 10L,
            ),
        ).isEqualTo(42_000L)
    }

    @Test
    fun `an active hold wins over stale state`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(
            resolveDisplayedPositionMs(
                dragPositionMs = null,
                hold = hold,
                statePositionMs = 20_000L,
                nowMs = 10L,
            ),
        ).isEqualTo(100_000L)
    }

    @Test
    fun `state wins once the hold caught up`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(
            resolveDisplayedPositionMs(
                dragPositionMs = null,
                hold = hold,
                statePositionMs = 100_400L,
                nowMs = 10L,
            ),
        ).isEqualTo(100_400L)
    }

    @Test
    fun `state wins after the hold timed out`() {
        val hold = ScrubHold.release(positionMs = 100_000L, nowMs = 0L)
        assertThat(
            resolveDisplayedPositionMs(
                dragPositionMs = null,
                hold = hold,
                statePositionMs = 20_000L,
                nowMs = SCRUB_HOLD_TIMEOUT_MS,
            ),
        ).isEqualTo(20_000L)
    }

    @Test
    fun `no drag and no hold shows state`() {
        assertThat(
            resolveDisplayedPositionMs(
                dragPositionMs = null,
                hold = null,
                statePositionMs = 20_000L,
                nowMs = 0L,
            ),
        ).isEqualTo(20_000L)
    }

    // --- setProgress with an unchanged target (edge feedback) ------------------

    @Test
    fun `progress seek is skipped when the target clamps to the current position`() {
        // Swipe back at 0:00, or forward at the very end: Slider returns false
        // so TalkBack gives edge feedback; seeking would restart/skip the track.
        assertThat(progressSeekOrNull(-5_000f, currentPositionMs = 0L, durationMs = duration)).isNull()
        assertThat(progressSeekOrNull(duration + 5_000f, currentPositionMs = duration, durationMs = duration)).isNull()
        assertThat(progressSeekOrNull(60_000f, currentPositionMs = 60_000L, durationMs = duration)).isNull()
    }

    @Test
    fun `progress seek passes through a real change and clamps it`() {
        assertThat(progressSeekOrNull(65_000f, currentPositionMs = 60_000L, durationMs = duration)).isEqualTo(65_000L)
        assertThat(progressSeekOrNull(duration + 5_000f, currentPositionMs = 220_000L, durationMs = duration))
            .isEqualTo(duration)
    }

    @Test
    fun `progress seek is skipped when there is nothing to seek in`() {
        assertThat(progressSeekOrNull(1_000f, currentPositionMs = 0L, durationMs = C.TIME_UNSET)).isNull()
        assertThat(progressSeekOrNull(Float.NaN, currentPositionMs = 0L, durationMs = duration)).isNull()
    }

    // --- ScrubSession: the drag + hold wiring ScrubBar uses ---------------------

    @Test
    fun `session with no drag and no hold shows state`() {
        val session = ScrubSession()
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = 0L)).isEqualTo(20_000L)
    }

    @Test
    fun `session shows the finger while dragging`() {
        val session = ScrubSession()
        session.drag(42_000L)
        assertThat(session.dragPositionMs).isEqualTo(42_000L)
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = 0L)).isEqualTo(42_000L)
    }

    @Test
    fun `cancelled drag goes back to state and leaves no hold`() {
        val session = ScrubSession()
        session.drag(42_000L)
        session.cancelDrag()
        assertThat(session.dragPositionMs).isNull()
        assertThat(session.hold).isNull()
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = 0L)).isEqualTo(20_000L)
    }

    @Test
    fun `release ends the drag and holds the released position over stale state`() {
        val session = ScrubSession()
        session.drag(100_000L)
        session.release(100_000L, nowMs = 1_000L)
        assertThat(session.dragPositionMs).isNull()
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = 1_100L)).isEqualTo(100_000L)
    }

    @Test
    fun `session drops the hold when state catches up and it stays dropped when playback drifts on`() {
        val session = ScrubSession()
        session.release(100_000L, nowMs = 0L)
        session.settle(statePositionMs = 100_200L, nowMs = 100L)
        assertThat(session.hold).isNull()
        // Playing on 1.5 s later: an undropped hold would read as active again.
        session.settle(statePositionMs = 101_700L, nowMs = 600L)
        assertThat(session.displayedPositionMs(statePositionMs = 101_700L, nowMs = 600L)).isEqualTo(101_700L)
    }

    @Test
    fun `session keeps the hold while state is stale and drops it at the timeout`() {
        val session = ScrubSession()
        session.release(100_000L, nowMs = 0L)
        session.settle(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS - 1)
        assertThat(session.hold).isNotNull()
        // Failed seek: state never moves. After the timeout the UI is back on state.
        session.settle(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS)
        assertThat(session.hold).isNull()
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = SCRUB_HOLD_TIMEOUT_MS))
            .isEqualTo(20_000L)
    }

    @Test
    fun `hold remaining time is null with no hold and counts down with one`() {
        val session = ScrubSession()
        assertThat(session.holdRemainingMs(nowMs = 0L)).isNull()
        session.release(100_000L, nowMs = 1_000L)
        assertThat(session.holdRemainingMs(nowMs = 1_500L)).isEqualTo(SCRUB_HOLD_TIMEOUT_MS - 500L)
    }

    @Test
    fun `a new release replaces the previous hold`() {
        val session = ScrubSession()
        session.release(100_000L, nowMs = 0L)
        session.release(30_000L, nowMs = 500L)
        assertThat(session.displayedPositionMs(statePositionMs = 20_000L, nowMs = 600L)).isEqualTo(30_000L)
        assertThat(session.holdRemainingMs(nowMs = 500L)).isEqualTo(SCRUB_HOLD_TIMEOUT_MS)
    }
}
