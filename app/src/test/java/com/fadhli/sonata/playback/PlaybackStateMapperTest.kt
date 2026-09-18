package com.fadhli.sonata.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * Covers [playerStateToUiState]'s mapping from a Media3 [Player] snapshot to
 * [PlaybackUiState] — the piece of `PlaybackController` this task's brief
 * calls out as needing unit coverage (mocked [Player], no real
 * `MediaController`/service).
 */
class PlaybackStateMapperTest {

    @Test
    fun `maps an empty player to no current track and an empty queue`() {
        val player = fakePlayer(items = emptyList(), currentIndex = C.INDEX_UNSET)

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.isConnected).isTrue()
        assertThat(state.currentTrack).isNull()
        assertThat(state.currentMediaItemIndex).isEqualTo(C.INDEX_UNSET)
        assertThat(state.queue).isEmpty()
    }

    @Test
    fun `maps a populated queue and current item`() {
        val first = mediaItem(id = 1L, title = "Sunspot")
        val second = mediaItem(id = 2L, title = "Waves")
        val player = fakePlayer(
            items = listOf(first, second),
            currentIndex = 1,
            isPlaying = true,
            positionMs = 12_000L,
            durationMs = 180_000L,
            shuffleModeEnabled = true,
            repeatMode = Player.REPEAT_MODE_ALL,
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.queue).hasSize(2)
        assertThat(state.queue.map { it.trackId }).containsExactly(1L, 2L).inOrder()
        assertThat(state.currentTrack?.trackId).isEqualTo(2L)
        assertThat(state.currentTrack?.title).isEqualTo("Waves")
        assertThat(state.currentMediaItemIndex).isEqualTo(1)
        assertThat(state.isPlaying).isTrue()
        assertThat(state.currentPositionMs).isEqualTo(12_000L)
        assertThat(state.durationMs).isEqualTo(180_000L)
        assertThat(state.shuffleModeEnabled).isTrue()
        assertThat(state.repeatMode).isEqualTo(RepeatMode.ALL)
    }

    @Test
    fun `maps isConnected through unchanged`() {
        val player = fakePlayer(items = emptyList(), currentIndex = C.INDEX_UNSET)

        val state = playerStateToUiState(player, isConnected = false)

        assertThat(state.isConnected).isFalse()
    }

    @Test
    fun `an unknown duration maps through as TIME_UNSET, not zero`() {
        val player = fakePlayer(
            items = listOf(mediaItem(id = 1L, title = "Buffering")),
            currentIndex = 0,
            durationMs = C.TIME_UNSET,
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.durationMs).isEqualTo(C.TIME_UNSET)
    }

    // ============= Shuffle order =============
    // Player.getMediaItemAt(index)/Player.mediaItemCount walk the Timeline's
    // windows in fixed insertion order — they never follow shuffle order.
    // A queue screen needs the queue in *actual play order* (what skip-next
    // will play), so when shuffleModeEnabled is true, playerStateToUiState
    // must walk Timeline.getFirstWindowIndex(true)/getNextWindowIndex(...,
    // true) instead of just `0 until mediaItemCount`.

    @Test
    fun `queue follows shuffle order, not insertion order, when shuffle is enabled`() {
        val first = mediaItem(id = 1L, title = "A")
        val second = mediaItem(id = 2L, title = "B")
        val third = mediaItem(id = 3L, title = "C")
        val player = fakePlayer(
            items = listOf(first, second, third),
            currentIndex = 0,
            shuffleModeEnabled = true,
            shuffleOrder = listOf(2, 0, 1),
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.queue.map { it.trackId }).containsExactly(3L, 1L, 2L).inOrder()
    }

    @Test
    fun `queue stays in insertion order when shuffle is disabled even if the timeline's shuffle order differs`() {
        val first = mediaItem(id = 1L, title = "A")
        val second = mediaItem(id = 2L, title = "B")
        val player = fakePlayer(
            items = listOf(first, second),
            currentIndex = 0,
            shuffleModeEnabled = false,
            shuffleOrder = listOf(1, 0),
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.queue.map { it.trackId }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `maps an empty player with shuffle enabled to an empty queue without crashing`() {
        val player = fakePlayer(items = emptyList(), currentIndex = C.INDEX_UNSET, shuffleModeEnabled = true)

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.queue).isEmpty()
    }

    @Test
    fun `currentMediaItemIndex is translated into play-order position, not left as the physical index`() {
        val first = mediaItem(id = 1L, title = "A")
        val second = mediaItem(id = 2L, title = "B")
        val third = mediaItem(id = 3L, title = "C")
        // Play order (window indices): 2, 0, 1 -- physical window 0 ("A") is
        // the second thing in play order, not the first.
        val player = fakePlayer(
            items = listOf(first, second, third),
            currentIndex = 0,
            shuffleModeEnabled = true,
            shuffleOrder = listOf(2, 0, 1),
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.currentMediaItemIndex).isEqualTo(1)
        // The row a queue screen highlights via state.queue[currentMediaItemIndex]
        // must be the track that's actually playing.
        assertThat(state.queue[state.currentMediaItemIndex].trackId).isEqualTo(1L)
    }

    @Test
    fun `currentMediaItemIndex stays INDEX_UNSET when shuffle is on but nothing is current`() {
        val player = fakePlayer(
            items = listOf(mediaItem(id = 1L, title = "A")),
            currentIndex = C.INDEX_UNSET,
            shuffleModeEnabled = true,
            shuffleOrder = listOf(0),
        )

        val state = playerStateToUiState(player, isConnected = true)

        assertThat(state.currentMediaItemIndex).isEqualTo(C.INDEX_UNSET)
    }

    // ============= windowIndicesInPlayOrder =============
    // The exact function PlaybackController's queue-mutation methods
    // (moveQueueItem/removeFromQueue/skipToQueueItem) reuse to translate a
    // play-order index (what the queue screen shows/targets) back into the
    // physical window index Media3's MediaController APIs require.

    @Test
    fun `windowIndicesInPlayOrder returns physical window indices in shuffle order`() {
        val player = fakePlayer(
            items = listOf(mediaItem(1L, "A"), mediaItem(2L, "B"), mediaItem(3L, "C")),
            currentIndex = 0,
            shuffleModeEnabled = true,
            shuffleOrder = listOf(2, 0, 1),
        )

        assertThat(windowIndicesInPlayOrder(player)).containsExactly(2, 0, 1).inOrder()
    }

    @Test
    fun `windowIndicesInPlayOrder returns insertion order when shuffle is disabled`() {
        val player = fakePlayer(
            items = listOf(mediaItem(1L, "A"), mediaItem(2L, "B")),
            currentIndex = 0,
            shuffleModeEnabled = false,
            shuffleOrder = listOf(1, 0),
        )

        assertThat(windowIndicesInPlayOrder(player)).containsExactly(0, 1).inOrder()
    }

    @Test
    fun `windowIndicesInPlayOrder is empty for an empty player, shuffle on or off`() {
        val shuffled = fakePlayer(items = emptyList(), currentIndex = C.INDEX_UNSET, shuffleModeEnabled = true)
        val notShuffled = fakePlayer(items = emptyList(), currentIndex = C.INDEX_UNSET, shuffleModeEnabled = false)

        assertThat(windowIndicesInPlayOrder(shuffled)).isEmpty()
        assertThat(windowIndicesInPlayOrder(notShuffled)).isEmpty()
    }

    private fun mediaItem(id: Long, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .build()

    private fun fakePlayer(
        items: List<MediaItem>,
        currentIndex: Int,
        isPlaying: Boolean = false,
        positionMs: Long = 0L,
        durationMs: Long = C.TIME_UNSET,
        shuffleModeEnabled: Boolean = false,
        repeatMode: Int = Player.REPEAT_MODE_OFF,
        // Window indices in actual play order. Defaults to insertion order
        // (identity mapping) — tests that care about shuffle pass a
        // genuinely reordered list.
        shuffleOrder: List<Int> = items.indices.toList(),
    ): Player = mockk<Player>(relaxed = true) {
        every { mediaItemCount } returns items.size
        every { getMediaItemAt(any()) } answers { items[firstArg()] }
        every { currentMediaItem } returns currentIndex.takeIf { it != C.INDEX_UNSET }?.let { items[it] }
        every { currentMediaItemIndex } returns currentIndex
        every { this@mockk.isPlaying } returns isPlaying
        every { currentPosition } returns positionMs
        every { duration } returns durationMs
        every { this@mockk.shuffleModeEnabled } returns shuffleModeEnabled
        every { this@mockk.repeatMode } returns repeatMode
        every { currentTimeline } returns fakeTimeline(shuffleOrder)
    }

    /**
     * A [Timeline] whose shuffle-order walk ([Timeline.getFirstWindowIndex]/
     * [Timeline.getNextWindowIndex] with `shuffleModeEnabled = true`) visits
     * window indices in [order], then reports [C.INDEX_UNSET] — exactly the
     * two methods [playerStateToUiState] needs, nothing else stubbed.
     */
    private fun fakeTimeline(order: List<Int>): Timeline = mockk<Timeline> {
        every { getFirstWindowIndex(true) } returns (order.firstOrNull() ?: C.INDEX_UNSET)
        every { getNextWindowIndex(any(), any(), true) } answers {
            val current = firstArg<Int>()
            val position = order.indexOf(current)
            if (position == -1 || position == order.lastIndex) C.INDEX_UNSET else order[position + 1]
        }
    }
}
