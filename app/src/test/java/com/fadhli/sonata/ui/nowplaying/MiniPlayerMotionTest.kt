package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import kotlin.math.PI
import org.junit.Test

class MiniPlayerMotionTest {

    private val step = (2 * PI / WAVE_BAR_COUNT).toFloat()
    private val twoPi = (2 * PI).toFloat()
    private val tol = 0.001f

    // ---- waveBarFraction

    @Test
    fun `at rest the middle bar is the peak`() {
        val fractions = (0 until WAVE_BAR_COUNT).map { waveBarFraction(0f, it) }
        assertThat(fractions[2]).isWithin(tol).of(WAVE_REST + WAVE_SWING)
        assertThat(fractions.max()).isEqualTo(fractions[2])
    }

    @Test
    fun `the resting silhouette is symmetric`() {
        assertThat(waveBarFraction(0f, 1)).isWithin(tol).of(waveBarFraction(0f, 3))
        assertThat(waveBarFraction(0f, 0)).isWithin(tol).of(waveBarFraction(0f, 4))
    }

    @Test
    fun `every bar stays inside the swing`() {
        var phase = 0f
        while (phase < 2 * twoPi) {
            for (bar in 0 until WAVE_BAR_COUNT) {
                val f = waveBarFraction(phase, bar)
                assertThat(f).isAtLeast(WAVE_REST - WAVE_SWING - tol)
                assertThat(f).isAtMost(WAVE_REST + WAVE_SWING + tol)
            }
            phase += 0.1f
        }
    }

    @Test
    fun `the wave repeats every full turn`() {
        for (bar in 0 until WAVE_BAR_COUNT) {
            assertThat(waveBarFraction(1.3f + twoPi, bar)).isWithin(tol).of(waveBarFraction(1.3f, bar))
        }
    }

    @Test
    fun `the peak travels left to right as the phase grows`() {
        // Bar i peaks when the phase is (i - 2) steps.
        assertThat(waveBarFraction(-step, 1)).isWithin(tol).of(WAVE_REST + WAVE_SWING)
        assertThat(waveBarFraction(0f, 2)).isWithin(tol).of(WAVE_REST + WAVE_SWING)
        assertThat(waveBarFraction(step, 3)).isWithin(tol).of(WAVE_REST + WAVE_SWING)
        assertThat(waveBarFraction(2 * step, 4)).isWithin(tol).of(WAVE_REST + WAVE_SWING)
    }

    @Test
    fun `each bar is its left neighbour a step later`() {
        for (bar in 1 until WAVE_BAR_COUNT) {
            assertThat(waveBarFraction(0.7f + step, bar)).isWithin(tol).of(waveBarFraction(0.7f, bar - 1))
        }
    }

    // ---- wipeDirection

    @Test
    fun `a higher position wipes forward`() {
        assertThat(wipeDirection(previousIndex = 2, newIndex = 3)).isEqualTo(WipeDirection.FORWARD)
    }

    @Test
    fun `a lower position wipes backward`() {
        assertThat(wipeDirection(previousIndex = 3, newIndex = 2)).isEqualTo(WipeDirection.BACKWARD)
    }

    @Test
    fun `an unchanged or unknown position wipes forward`() {
        assertThat(wipeDirection(previousIndex = 2, newIndex = 2)).isEqualTo(WipeDirection.FORWARD)
        assertThat(wipeDirection(previousIndex = 2, newIndex = -1)).isEqualTo(WipeDirection.FORWARD)
        assertThat(wipeDirection(previousIndex = -1, newIndex = 0)).isEqualTo(WipeDirection.FORWARD)
    }

    @Test
    fun `with repeat all, skipping next off the last track wraps forward`() {
        assertThat(wipeDirection(previousIndex = 4, newIndex = 0, queueSize = 5, repeatAll = true))
            .isEqualTo(WipeDirection.FORWARD)
    }

    @Test
    fun `with repeat all, skipping previous off the first track wraps backward`() {
        assertThat(wipeDirection(previousIndex = 0, newIndex = 4, queueSize = 5, repeatAll = true))
            .isEqualTo(WipeDirection.BACKWARD)
    }

    @Test
    fun `without repeat all the wrap shape is an ordinary jump`() {
        assertThat(wipeDirection(previousIndex = 4, newIndex = 0, queueSize = 5, repeatAll = false))
            .isEqualTo(WipeDirection.BACKWARD)
        assertThat(wipeDirection(previousIndex = 0, newIndex = 4, queueSize = 5, repeatAll = false))
            .isEqualTo(WipeDirection.FORWARD)
    }

    @Test
    fun `a two-track queue is ambiguous so it is never treated as a wrap`() {
        // 1 to 0 is an ordinary skip previous, 0 to 1 an ordinary skip next, repeat all or not.
        assertThat(wipeDirection(previousIndex = 1, newIndex = 0, queueSize = 2, repeatAll = true))
            .isEqualTo(WipeDirection.BACKWARD)
        assertThat(wipeDirection(previousIndex = 0, newIndex = 1, queueSize = 2, repeatAll = true))
            .isEqualTo(WipeDirection.FORWARD)
    }

    // ---- swipeAction

    @Test
    fun `a long left swipe skips to the next track`() {
        assertThat(swipeAction(totalDragPx = -100f, thresholdPx = 64f)).isEqualTo(SwipeAction.SKIP_NEXT)
    }

    @Test
    fun `a long right swipe skips to the previous track`() {
        assertThat(swipeAction(totalDragPx = 100f, thresholdPx = 64f)).isEqualTo(SwipeAction.SKIP_PREVIOUS)
    }

    @Test
    fun `a short drag does nothing`() {
        assertThat(swipeAction(totalDragPx = -63.9f, thresholdPx = 64f)).isEqualTo(SwipeAction.NONE)
        assertThat(swipeAction(totalDragPx = 63.9f, thresholdPx = 64f)).isEqualTo(SwipeAction.NONE)
        assertThat(swipeAction(totalDragPx = 0f, thresholdPx = 64f)).isEqualTo(SwipeAction.NONE)
    }

    @Test
    fun `exactly the threshold counts`() {
        assertThat(swipeAction(totalDragPx = -64f, thresholdPx = 64f)).isEqualTo(SwipeAction.SKIP_NEXT)
        assertThat(swipeAction(totalDragPx = 64f, thresholdPx = 64f)).isEqualTo(SwipeAction.SKIP_PREVIOUS)
    }
}
