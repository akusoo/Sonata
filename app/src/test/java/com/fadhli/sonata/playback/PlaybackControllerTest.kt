package com.fadhli.sonata.playback

import android.content.Context
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [PlaybackController]'s actual `connect()`/`release()` binding to a real,
 * running `PlaybackService` needs Android's real service-binding machinery
 * (`MediaController.Builder(...).buildAsync()`) and so needs a real device
 * or emulator to verify — not covered here, see the class kdoc. This covers
 * what *is* plain-JVM-testable without that machinery: a controller that
 * hasn't connected yet (or has never been asked to) exposes a well-defined
 * "disconnected" [PlaybackUiState] rather than an undefined/crashing one —
 * the guarantee ViewModels created before connection completes rely on —
 * and that every transport method genuinely no-ops rather than throwing in
 * that state, a contract the class kdoc claims but which needs its own
 * assertion, not just inspection.
 */
class PlaybackControllerTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun newDisconnectedController() = PlaybackController(
        context = mockk<Context>(relaxed = true),
        preferencesRepository = mockk<PreferencesRepository>(relaxed = true),
        scope = CoroutineScope(UnconfinedTestDispatcher()),
    )

    @Test
    fun `state starts at DISCONNECTED before connect() is called`() {
        val controller = newDisconnectedController()

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
        assertThat(controller.state.value.isConnected).isFalse()
    }

    @Test
    fun `transport methods no-op safely before connect() is called`() {
        val controller = newDisconnectedController()

        // None of these should throw, and none should change state away
        // from DISCONNECTED — every one of them null-safely no-ops on a
        // null `controller` field until connect() actually binds.
        controller.play()
        controller.pause()
        controller.togglePlayPause()
        controller.seekTo(1_000L)
        controller.playQueue(emptyList())
        controller.setShuffleModeEnabled(true)
        controller.toggleShuffle()
        controller.cycleRepeatMode()
        controller.skipToNext()
        controller.skipToPrevious()
        controller.moveQueueItem(0, 1)
        controller.removeFromQueue(0)
        controller.skipToQueueItem(0)
        // playNext needs a Track; build a fake one for this test
        val fakeTrack = com.fadhli.sonata.data.model.Track(
            id = 1L,
            title = "Test Track",
            artist = "Test Artist",
            artistId = 1L,
            album = "Test Album",
            albumId = 1L,
            durationMs = 180_000L,
            trackNumber = null,
            dateAddedSeconds = 0L,
            contentUri = mockk<android.net.Uri>(relaxed = true),
            albumArtUri = mockk<android.net.Uri>(relaxed = true),
        )
        controller.playNext(fakeTrack)
        controller.persistStateNow()

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `restoreLastPlayedState no-ops safely before connect() is called`() = runTest {
        val controller = newDisconnectedController()

        controller.restoreLastPlayedState(emptyList(), emptyList())

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }

    // --- addToQueue pure helper ---

    @Test
    fun `addToQueueInsertIndex returns mediaItemCount when appending to non-empty queue`() {
        val currentIndex = 2
        val queueSize = 5

        val insertIndex = addToQueueInsertIndex(currentIndex, queueSize)

        assertThat(insertIndex).isEqualTo(queueSize)
    }

    @Test
    fun `addToQueueInsertIndex returns 0 when queue is empty`() {
        val queueSize = 0

        val insertIndex = addToQueueInsertIndex(0, queueSize)

        assertThat(insertIndex).isEqualTo(0)
    }

    @Test
    fun `addToQueueInsertIndex returns mediaItemCount even when at end of queue`() {
        val currentIndex = 4
        val queueSize = 5

        val insertIndex = addToQueueInsertIndex(currentIndex, queueSize)

        assertThat(insertIndex).isEqualTo(queueSize)
    }

    // --- clearQueueRanges pure helper ---

    @Test
    fun `clearQueueRanges with current at start removes only items after`() {
        val currentIndex = 0
        val itemCount = 5

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).containsExactly(IntRange(1, 4))
    }

    @Test
    fun `clearQueueRanges with current at middle removes after then before`() {
        val currentIndex = 2
        val itemCount = 5

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).containsExactly(IntRange(3, 4), IntRange(0, 1)).inOrder()
    }

    @Test
    fun `clearQueueRanges with current at end removes only items before`() {
        val currentIndex = 4
        val itemCount = 5

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).containsExactly(IntRange(0, 3))
    }

    @Test
    fun `clearQueueRanges with only one item returns empty list`() {
        val currentIndex = 0
        val itemCount = 1

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).isEmpty()
    }

    @Test
    fun `clearQueueRanges with negative current index returns empty list`() {
        val currentIndex = -1
        val itemCount = 5

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).isEmpty()
    }

    @Test
    fun `clearQueueRanges with current index at or beyond itemCount returns empty list`() {
        val currentIndex = 5
        val itemCount = 5

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).isEmpty()
    }

    @Test
    fun `clearQueueRanges with empty queue returns empty list`() {
        val currentIndex = 0
        val itemCount = 0

        val ranges = clearQueueRanges(currentIndex, itemCount)

        assertThat(ranges).isEmpty()
    }

    @Test
    fun `clearQueueRanges removal order preserves current item when applied sequentially`() {
        val currentIndex = 2
        val itemCount = 5
        val ranges = clearQueueRanges(currentIndex, itemCount)

        // Apply the ranges by INDEX, in the order they are emitted, like removeMediaItems(from, toExclusive):
        // an index-shift bug (head removed before tail) would drop the wrong element or throw.
        val items = (0 until itemCount).toMutableList()
        ranges.forEach { range -> items.subList(range.first, range.last + 1).clear() }

        assertThat(items).containsExactly(currentIndex)
    }

    @Test
    fun `addToQueue no-ops safely before connect() is called`() {
        val controller = newDisconnectedController()
        val fakeTrack = com.fadhli.sonata.data.model.Track(
            id = 1L,
            title = "Test Track",
            artist = "Test Artist",
            artistId = 1L,
            album = "Test Album",
            albumId = 1L,
            durationMs = 180_000L,
            trackNumber = null,
            dateAddedSeconds = 0L,
            contentUri = mockk<android.net.Uri>(relaxed = true),
            albumArtUri = mockk<android.net.Uri>(relaxed = true),
        )

        controller.addToQueue(fakeTrack)

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }

    @Test
    fun `clearQueue no-ops safely before connect() is called`() {
        val controller = newDisconnectedController()

        controller.clearQueue()

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }
}
