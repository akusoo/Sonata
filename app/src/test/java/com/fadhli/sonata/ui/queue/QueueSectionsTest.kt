package com.fadhli.sonata.ui.queue

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The Queue screen splits the play-order queue into NOW PLAYING (the current
 * item) and UP NEXT (everything after it). The rows in UP NEXT must still hand
 * the view model the REAL queue index for onReorder / onRemove / onQueueItemClick,
 * so this mapping is the one place a desync could hide.
 */
class QueueSectionsTest {

    // ---- hasCurrentRow

    @Test
    fun `a valid current index has a now playing row`() {
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = 0)).isTrue()
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = 2)).isTrue()
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = 4)).isTrue()
    }

    @Test
    fun `no current item means no now playing row`() {
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = -1)).isFalse()
    }

    @Test
    fun `a current index past the end has no now playing row`() {
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = 5)).isFalse()
        assertThat(hasCurrentRow(queueSize = 5, currentIndex = 99)).isFalse()
    }

    @Test
    fun `an empty queue has no now playing row`() {
        assertThat(hasCurrentRow(queueSize = 0, currentIndex = 0)).isFalse()
        assertThat(hasCurrentRow(queueSize = 0, currentIndex = -1)).isFalse()
    }

    // ---- upNextCount

    @Test
    fun `up next is everything after the current item`() {
        assertThat(upNextCount(queueSize = 5, currentIndex = 0)).isEqualTo(4)
        assertThat(upNextCount(queueSize = 5, currentIndex = 2)).isEqualTo(2)
    }

    @Test
    fun `nothing is up next when the current item is last`() {
        assertThat(upNextCount(queueSize = 5, currentIndex = 4)).isEqualTo(0)
    }

    @Test
    fun `with no current item the whole queue is up next`() {
        assertThat(upNextCount(queueSize = 5, currentIndex = -1)).isEqualTo(5)
    }

    @Test
    fun `a current index past the end leaves nothing up next`() {
        assertThat(upNextCount(queueSize = 5, currentIndex = 5)).isEqualTo(0)
        assertThat(upNextCount(queueSize = 5, currentIndex = 99)).isEqualTo(0)
    }

    @Test
    fun `an unexpectedly low current index is treated as none`() {
        assertThat(upNextCount(queueSize = 5, currentIndex = -7)).isEqualTo(5)
    }

    @Test
    fun `an empty queue has nothing up next`() {
        assertThat(upNextCount(queueSize = 0, currentIndex = -1)).isEqualTo(0)
        assertThat(upNextCount(queueSize = 0, currentIndex = 0)).isEqualTo(0)
    }

    // ---- upNextQueueIndex

    @Test
    fun `the first up next row is the item right after the current one`() {
        assertThat(upNextQueueIndex(position = 0, currentIndex = 0)).isEqualTo(1)
        assertThat(upNextQueueIndex(position = 0, currentIndex = 3)).isEqualTo(4)
    }

    @Test
    fun `later up next rows keep counting from there`() {
        assertThat(upNextQueueIndex(position = 2, currentIndex = 1)).isEqualTo(4)
    }

    @Test
    fun `with no current item the position is the queue index`() {
        assertThat(upNextQueueIndex(position = 0, currentIndex = -1)).isEqualTo(0)
        assertThat(upNextQueueIndex(position = 3, currentIndex = -1)).isEqualTo(3)
    }

    @Test
    fun `an unexpectedly low current index maps like none`() {
        assertThat(upNextQueueIndex(position = 2, currentIndex = -7)).isEqualTo(2)
    }

    @Test
    fun `every up next position maps to a distinct in-range queue index after the current item`() {
        val queueSize = 7
        val currentIndex = 2
        val mapped = (0 until upNextCount(queueSize, currentIndex)).map { upNextQueueIndex(it, currentIndex) }
        assertThat(mapped).containsExactly(3, 4, 5, 6).inOrder()
        assertThat(mapped.all { it in (currentIndex + 1) until queueSize }).isTrue()
    }

    // ---- displayedUpNextCount / hiddenUpNextCount (20-row cap)

    @Test
    fun `an up next at or under the cap is shown whole with nothing hidden`() {
        // queue of 21, current at 1 -> 19 up next
        assertThat(displayedUpNextCount(queueSize = 21, currentIndex = 1)).isEqualTo(19)
        assertThat(hiddenUpNextCount(queueSize = 21, currentIndex = 1)).isEqualTo(0)
        // exactly 20 up next: queue of 21, current at 0
        assertThat(displayedUpNextCount(queueSize = 21, currentIndex = 0)).isEqualTo(20)
        assertThat(hiddenUpNextCount(queueSize = 21, currentIndex = 0)).isEqualTo(0)
    }

    @Test
    fun `an up next over the cap shows 20 and hides the rest`() {
        // queue of 100, current at 9 -> 90 up next
        assertThat(displayedUpNextCount(queueSize = 100, currentIndex = 9)).isEqualTo(20)
        assertThat(hiddenUpNextCount(queueSize = 100, currentIndex = 9)).isEqualTo(70)
    }

    @Test
    fun `one over the cap hides exactly one`() {
        assertThat(displayedUpNextCount(queueSize = 22, currentIndex = 0)).isEqualTo(20)
        assertThat(hiddenUpNextCount(queueSize = 22, currentIndex = 0)).isEqualTo(1)
    }

    @Test
    fun `nothing current caps the whole queue`() {
        assertThat(displayedUpNextCount(queueSize = 30, currentIndex = -1)).isEqualTo(20)
        assertThat(hiddenUpNextCount(queueSize = 30, currentIndex = -1)).isEqualTo(10)
    }

    @Test
    fun `nothing after the current item shows and hides nothing`() {
        assertThat(displayedUpNextCount(queueSize = 5, currentIndex = 4)).isEqualTo(0)
        assertThat(hiddenUpNextCount(queueSize = 5, currentIndex = 4)).isEqualTo(0)
    }

    @Test
    fun `a custom cap is honoured`() {
        assertThat(displayedUpNextCount(queueSize = 10, currentIndex = 0, cap = 3)).isEqualTo(3)
        assertThat(hiddenUpNextCount(queueSize = 10, currentIndex = 0, cap = 3)).isEqualTo(6)
    }

    @Test
    fun `displayed plus hidden is always the full up next count`() {
        for (size in 0..60) for (current in -1 until size.coerceAtLeast(1)) {
            assertThat(displayedUpNextCount(size, current) + hiddenUpNextCount(size, current))
                .isEqualTo(upNextCount(size, current))
        }
    }

    @Test
    fun `the display caps are 20`() {
        assertThat(UP_NEXT_DISPLAY_CAP).isEqualTo(20)
        assertThat(HISTORY_DISPLAY_CAP).isEqualTo(20)
    }
}
