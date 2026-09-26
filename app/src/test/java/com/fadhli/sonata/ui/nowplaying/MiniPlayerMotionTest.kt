package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MiniPlayerMotionTest {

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
