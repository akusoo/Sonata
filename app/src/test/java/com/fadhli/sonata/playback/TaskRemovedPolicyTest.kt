package com.fadhli.sonata.playback

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * Covers [shouldStopOnTaskRemoved]'s stop/keep-alive decision — this logic
 * previously shipped with a missing [Player.STATE_ENDED] case (a queue that
 * ran to completion was treated as "still playing"), so it's worth a
 * regression test, not just a passing glance.
 */
class TaskRemovedPolicyTest {

    @Test
    fun `stops when player is null`() {
        assertThat(shouldStopOnTaskRemoved(null)).isTrue()
    }

    @Test
    fun `stops when playWhenReady is false`() {
        val player = fakePlayer(playWhenReady = false, mediaItemCount = 1, playbackState = Player.STATE_READY)

        assertThat(shouldStopOnTaskRemoved(player)).isTrue()
    }

    @Test
    fun `stops when the queue is empty`() {
        val player = fakePlayer(playWhenReady = true, mediaItemCount = 0, playbackState = Player.STATE_READY)

        assertThat(shouldStopOnTaskRemoved(player)).isTrue()
    }

    @Test
    fun `stops when the queue ran to completion`() {
        // The regression case: playWhenReady stays true and the queue stays
        // non-empty even after the last track finishes.
        val player = fakePlayer(playWhenReady = true, mediaItemCount = 1, playbackState = Player.STATE_ENDED)

        assertThat(shouldStopOnTaskRemoved(player)).isTrue()
    }

    @Test
    fun `keeps running while actively playing`() {
        val player = fakePlayer(playWhenReady = true, mediaItemCount = 1, playbackState = Player.STATE_READY)

        assertThat(shouldStopOnTaskRemoved(player)).isFalse()
    }

    @Test
    fun `keeps running while buffering`() {
        val player = fakePlayer(playWhenReady = true, mediaItemCount = 1, playbackState = Player.STATE_BUFFERING)

        assertThat(shouldStopOnTaskRemoved(player)).isFalse()
    }

    private fun fakePlayer(
        playWhenReady: Boolean,
        mediaItemCount: Int,
        playbackState: Int,
    ): Player = mockk<Player>(relaxed = true) {
        every { this@mockk.playWhenReady } returns playWhenReady
        every { this@mockk.mediaItemCount } returns mediaItemCount
        every { this@mockk.playbackState } returns playbackState
    }
}
