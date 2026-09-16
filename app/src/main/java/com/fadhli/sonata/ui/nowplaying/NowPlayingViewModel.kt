package com.fadhli.sonata.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * Drives the Now Playing screen. Deliberately thin: [PlaybackController.state]
 * (a [PlaybackUiState]) is already the screen-agnostic playback state
 * `docs/ARCHITECTURE.md` describes ViewModels collecting directly — there's
 * no Now-Playing-specific field this screen needs that isn't already there,
 * so this class doesn't map it into a second, near-identical UI state type.
 * Its only job is forwarding [state] and the transport intents
 * [NowPlayingScreen] raises to the one place per `docs/ARCHITECTURE.md`
 * allowed to call them: [PlaybackController].
 *
 * `playback/` work (connection lifecycle, `MediaController` binding, the
 * state mapping itself) stays [PlaybackController]'s job — this class is UI
 * wiring, not playback logic.
 */
class NowPlayingViewModel(
    private val playbackController: PlaybackController,
) : ViewModel() {

    val uiState: StateFlow<PlaybackUiState> = playbackController.state

    fun onPlayPauseClick() = playbackController.togglePlayPause()

    fun onSkipNextClick() = playbackController.skipToNext()

    fun onSkipPreviousClick() = playbackController.skipToPrevious()

    fun onSeek(positionMs: Long) = playbackController.seekTo(positionMs)

    fun onShuffleClick() = playbackController.toggleShuffle()

    fun onRepeatClick() = playbackController.cycleRepeatMode()

    class Factory(
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return NowPlayingViewModel(playbackController) as T
        }
    }
}
