package com.fadhli.sonata.ui.queue

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [dragTargetIndex] — the pixel-offset-to-target-index arithmetic
 * behind [QueueScreen]'s hand-rolled drag-to-reorder, pulled out as a pure
 * function so it's unit-testable without a real drag gesture/`LazyColumn`
 * layout pass, same reasoning as `PlaybackController`'s queue-index-math
 * functions (see `QueueMutationTest`).
 */
class QueueDragMathTest {

    @Test
    fun `zero offset keeps the dragged index`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 0f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(2)
    }

    @Test
    fun `an offset under half an item height rounds back to the dragged index`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 40f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(2)
    }

    @Test
    fun `an offset past half an item height downward moves to the next index`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 60f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(3)
    }

    @Test
    fun `an offset past half an item height upward moves to the previous index`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = -60f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(1)
    }

    @Test
    fun `a large downward offset clamps to the last index instead of overshooting`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 1000f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(4)
    }

    @Test
    fun `a large upward offset clamps to the first index instead of going negative`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = -1000f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(0)
    }

    @Test
    fun `moving several items down lands on the correct index`() {
        assertThat(dragTargetIndex(draggedIndex = 0, dragOffsetPx = 250f, itemHeightPx = 100f, itemCount = 5))
            .isEqualTo(3)
    }

    @Test
    fun `an unmeasured item height (zero or negative) is a safe no-op`() {
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 500f, itemHeightPx = 0f, itemCount = 5))
            .isEqualTo(2)
        assertThat(dragTargetIndex(draggedIndex = 2, dragOffsetPx = 500f, itemHeightPx = -10f, itemCount = 5))
            .isEqualTo(2)
    }

    @Test
    fun `an empty list is a safe no-op`() {
        assertThat(dragTargetIndex(draggedIndex = 0, dragOffsetPx = 500f, itemHeightPx = 100f, itemCount = 0))
            .isEqualTo(0)
    }
}
