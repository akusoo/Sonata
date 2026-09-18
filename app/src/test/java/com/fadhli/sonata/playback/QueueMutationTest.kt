package com.fadhli.sonata.playback

import androidx.media3.common.C
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests for pure index-math functions supporting queue mutations
 * ([PlaybackController.moveQueueItem], [PlaybackController.removeFromQueue],
 * [PlaybackController.skipToQueueItem], [PlaybackController.playNext]).
 *
 * These functions are extracted from [PlaybackController] to avoid needing a
 * real `MediaController` when verifying edge cases in queue index arithmetic.
 * Pulled out the same way as [clampQueueStartIndex] — see [ClampQueueStartIndexTest].
 */
class QueueMutationTest {

    // ============= playNextInsertIndex =============
    // Tests for determining where to insert a new track when calling playNext()

    @Test
    fun `playNextInsertIndex returns 0 when queue is empty`() {
        assertThat(playNextInsertIndex(currentMediaItemIndex = C.INDEX_UNSET, queueSize = 0))
            .isEqualTo(0)
    }

    @Test
    fun `playNextInsertIndex returns 0 when nothing is playing INDEX_UNSET`() {
        assertThat(playNextInsertIndex(currentMediaItemIndex = C.INDEX_UNSET, queueSize = 5))
            .isEqualTo(0)
    }

    @Test
    fun `playNextInsertIndex returns currentIndex plus 1 when playing at start of queue`() {
        assertThat(playNextInsertIndex(currentMediaItemIndex = 0, queueSize = 5))
            .isEqualTo(1)
    }

    @Test
    fun `playNextInsertIndex returns currentIndex plus 1 when playing in middle of queue`() {
        assertThat(playNextInsertIndex(currentMediaItemIndex = 2, queueSize = 5))
            .isEqualTo(3)
    }

    @Test
    fun `playNextInsertIndex returns currentIndex plus 1 when playing at end of queue`() {
        // Current item is at index 4 (last item in a 5-item queue)
        // Insert at index 5 (after the current item)
        assertThat(playNextInsertIndex(currentMediaItemIndex = 4, queueSize = 5))
            .isEqualTo(5)
    }

    @Test
    fun `playNextInsertIndex handles single-item queue by inserting at index 1`() {
        assertThat(playNextInsertIndex(currentMediaItemIndex = 0, queueSize = 1))
            .isEqualTo(1)
    }

    // ============= Index validation for move/remove/skip =============
    // Tests for bounds-checking queue indices

    @Test
    fun `isValidQueueIndex returns false for negative index`() {
        assertThat(isValidQueueIndex(-1, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidQueueIndex returns false for index at or past queueSize`() {
        assertThat(isValidQueueIndex(5, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidQueueIndex returns false for index way out of bounds`() {
        assertThat(isValidQueueIndex(100, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidQueueIndex returns false for empty queue even index 0`() {
        assertThat(isValidQueueIndex(0, queueSize = 0))
            .isFalse()
    }

    @Test
    fun `isValidQueueIndex returns true for first item`() {
        assertThat(isValidQueueIndex(0, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidQueueIndex returns true for last item`() {
        assertThat(isValidQueueIndex(4, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidQueueIndex returns true for middle item`() {
        assertThat(isValidQueueIndex(2, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidQueueIndex returns true for single-item queue`() {
        assertThat(isValidQueueIndex(0, queueSize = 1))
            .isTrue()
    }

    // ============= Move operation validation =============
    // Tests for moveQueueItem() bounds checking

    @Test
    fun `isValidMoveIndices returns false when queue is empty`() {
        assertThat(isValidMoveIndices(from = 0, to = 1, queueSize = 0))
            .isFalse()
    }

    @Test
    fun `isValidMoveIndices returns false when from index is negative`() {
        assertThat(isValidMoveIndices(from = -1, to = 2, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidMoveIndices returns false when to index is negative`() {
        assertThat(isValidMoveIndices(from = 1, to = -1, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidMoveIndices returns false when from index at or past queueSize`() {
        assertThat(isValidMoveIndices(from = 5, to = 2, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidMoveIndices returns false when to index at or past queueSize`() {
        assertThat(isValidMoveIndices(from = 2, to = 5, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `isValidMoveIndices returns true when moving first to last`() {
        assertThat(isValidMoveIndices(from = 0, to = 4, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidMoveIndices returns true when moving last to first`() {
        assertThat(isValidMoveIndices(from = 4, to = 0, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidMoveIndices returns true when moving middle to middle`() {
        assertThat(isValidMoveIndices(from = 1, to = 3, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidMoveIndices returns true when moving to same position`() {
        // Moving an item to its current position is a no-op but valid
        assertThat(isValidMoveIndices(from = 2, to = 2, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `isValidMoveIndices returns true for single-item queue moving to itself`() {
        assertThat(isValidMoveIndices(from = 0, to = 0, queueSize = 1))
            .isTrue()
    }

    // ============= Remove operation validation =============
    // Tests for removeFromQueue() bounds checking

    @Test
    fun `removeFromQueue with empty queue is invalid`() {
        assertThat(isValidQueueIndex(0, queueSize = 0))
            .isFalse()
    }

    @Test
    fun `removeFromQueue with negative index is invalid`() {
        assertThat(isValidQueueIndex(-1, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `removeFromQueue with index at or past queueSize is invalid`() {
        assertThat(isValidQueueIndex(5, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `removeFromQueue with first item is valid`() {
        assertThat(isValidQueueIndex(0, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `removeFromQueue with last item is valid`() {
        assertThat(isValidQueueIndex(4, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `removeFromQueue with middle item is valid`() {
        assertThat(isValidQueueIndex(2, queueSize = 5))
            .isTrue()
    }

    // ============= Skip to item validation =============
    // Tests for skipToQueueItem() bounds checking (uses same validation as remove)

    @Test
    fun `skipToQueueItem with empty queue is invalid`() {
        assertThat(isValidQueueIndex(0, queueSize = 0))
            .isFalse()
    }

    @Test
    fun `skipToQueueItem with negative index is invalid`() {
        assertThat(isValidQueueIndex(-1, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `skipToQueueItem with index at or past queueSize is invalid`() {
        assertThat(isValidQueueIndex(5, queueSize = 5))
            .isFalse()
    }

    @Test
    fun `skipToQueueItem with first item is valid`() {
        assertThat(isValidQueueIndex(0, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `skipToQueueItem with last item is valid`() {
        assertThat(isValidQueueIndex(4, queueSize = 5))
            .isTrue()
    }

    @Test
    fun `skipToQueueItem with middle item is valid`() {
        assertThat(isValidQueueIndex(2, queueSize = 5))
            .isTrue()
    }
}
