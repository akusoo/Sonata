package com.fadhli.sonata.ui.nowplaying

import com.fadhli.sonata.playback.PlaybackUiState

/**
 * State of the Now Playing screen: combines [PlaybackUiState] with the current
 * track's favorite status. Now that the screen can toggle favorites, the
 * ViewModel needs to derive the favorite status reactively alongside playback
 * state, rather than just forwarding [PlaybackController.state] directly.
 */
data class NowPlayingUiState(
    val playback: PlaybackUiState,
    val isCurrentTrackFavorite: Boolean,
)
