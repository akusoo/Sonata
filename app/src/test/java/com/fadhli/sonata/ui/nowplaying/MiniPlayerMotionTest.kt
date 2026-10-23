package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MiniPlayerMotionTest {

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
