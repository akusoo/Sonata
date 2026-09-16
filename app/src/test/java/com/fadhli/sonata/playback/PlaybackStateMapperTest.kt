package com.fadhli.sonata.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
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
    }
}
