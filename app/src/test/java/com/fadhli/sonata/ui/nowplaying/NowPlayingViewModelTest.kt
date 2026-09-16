package com.fadhli.sonata.ui.nowplaying

import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/**
 * [NowPlayingViewModel] is a thin forwarder — no branching logic of its own
 * — so these tests just lock the wiring: [NowPlayingViewModel.uiState] is
 * genuinely [PlaybackController.state] (not a copy that could drift), and
 * each intent calls the one correct [PlaybackController] method, not a
 * typo'd neighbor.
 */
class NowPlayingViewModelTest {

    private val controllerState = MutableStateFlow(PlaybackUiState.DISCONNECTED)
    private val controller = mockk<PlaybackController>(relaxed = true) {
        every { state } returns controllerState
    }
    private val viewModel = NowPlayingViewModel(controller)

    @Test
    fun `uiState is PlaybackController's state`() {
        assertThat(viewModel.uiState).isSameInstanceAs(controllerState)
    }

    @Test
    fun `onPlayPauseClick calls togglePlayPause`() {
        viewModel.onPlayPauseClick()
        verify(exactly = 1) { controller.togglePlayPause() }
    }

    @Test
    fun `onSkipNextClick calls skipToNext`() {
        viewModel.onSkipNextClick()
        verify(exactly = 1) { controller.skipToNext() }
    }

    @Test
    fun `onSkipPreviousClick calls skipToPrevious`() {
        viewModel.onSkipPreviousClick()
        verify(exactly = 1) { controller.skipToPrevious() }
    }

    @Test
    fun `onSeek calls seekTo with the given position`() {
        viewModel.onSeek(42_000L)
        verify(exactly = 1) { controller.seekTo(42_000L) }
    }

    @Test
    fun `onShuffleClick calls toggleShuffle`() {
        viewModel.onShuffleClick()
        verify(exactly = 1) { controller.toggleShuffle() }
    }

    @Test
    fun `onRepeatClick calls cycleRepeatMode`() {
        viewModel.onRepeatClick()
        verify(exactly = 1) { controller.cycleRepeatMode() }
    }
}
