package com.fadhli.sonata.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives the Now Playing screen. Combines [PlaybackController.state] with the
 * current track's favorite status from [FavoriteRepository]. The screen's
 * favorite toggle requires knowing whether the track is liked; this ViewModel
 * reactively switches the favorite flow keyed on the current track's ID so the
 * toggle always reflects the right track.
 *
 * Transport intents ([NowPlayingScreen] raises) forward to [PlaybackController].
 * `playback/` work (connection lifecycle, `MediaController` binding) stays
 * [PlaybackController]'s job — this class wires UI state and favorite toggles.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NowPlayingViewModel(
    private val playbackController: PlaybackController,
    private val favoriteRepository: FavoriteRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<NowPlayingUiState> = playbackController.state
        .flatMapLatest { playbackState ->
            // Switch favorite flow whenever the current track changes
            val currentTrackId = playbackState.currentTrack?.trackId
            if (currentTrackId == null) {
                // No track playing — favorite status is false
                flowOf(NowPlayingUiState(playbackState, false))
            } else {
                // Watch the favorite status of the current track
                favoriteRepository.isFavorite(currentTrackId)
                    .map { isFavorite -> NowPlayingUiState(playbackState, isFavorite) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NowPlayingUiState(
                playback = playbackController.state.value,
                isCurrentTrackFavorite = false,
            ),
        )

    private var shuffleOnInFlight = false

    fun onPlayPauseClick() = playbackController.togglePlayPause()

    fun onSkipNextClick() = playbackController.skipToNext()

    fun onSkipPreviousClick() = playbackController.skipToPrevious()

    fun onSeek(positionMs: Long) = playbackController.seekTo(positionMs)

    /**
     * Turning shuffle on hands the whole library to the controller (it starts smart shuffle when Up Next is
     * empty); turning it off needs no library. Reads [PlaybackController.state] directly for the same reason
     * [onToggleFavoriteClick] does.
     */
    fun onShuffleClick() {
        if (playbackController.state.value.shuffleModeEnabled) {
            playbackController.toggleShuffle(emptyList())
        } else {
            // A second tap while the library read is still running would reach the controller as a toggle-off.
            if (shuffleOnInFlight) return
            shuffleOnInFlight = true
            viewModelScope.launch {
                try {
                    playbackController.toggleShuffle(mediaLibraryRepository.tracks().first())
                } finally {
                    shuffleOnInFlight = false
                }
            }
        }
    }

    fun onRepeatClick() = playbackController.cycleRepeatMode()

    fun onToggleFavoriteClick() {
        // Reads playbackController.state.value directly, not
        // uiState.value.playback — uiState is a WhileSubscribed-shared
        // StateFlow whose .value can lag behind the real playback state
        // until something is actively collecting it (its initialValue is a
        // one-time snapshot taken at construction; between collectors, it
        // doesn't track playbackController.state). playbackController.state
        // itself has no such staleness window — it's always current.
        val currentTrackId = playbackController.state.value.currentTrack?.trackId
        if (currentTrackId != null) {
            viewModelScope.launch {
                favoriteRepository.toggleFavorite(currentTrackId)
            }
        }
    }

    class Factory(
        private val playbackController: PlaybackController,
        private val favoriteRepository: FavoriteRepository,
        private val mediaLibraryRepository: MediaLibraryRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return NowPlayingViewModel(playbackController, favoriteRepository, mediaLibraryRepository) as T
        }
    }
}
