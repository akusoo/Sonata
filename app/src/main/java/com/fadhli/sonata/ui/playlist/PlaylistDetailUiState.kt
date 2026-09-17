package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.model.Track

/**
 * State of the playlist detail screen. Distinguishes between the initial
 * loading state and the loaded state (which covers both populated and empty
 * track lists).
 */
sealed interface PlaylistDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : PlaylistDetailUiState

    /**
     * Loaded state. Contains the playlist name and its ordered track list.
     * An empty track list indicates no tracks in this playlist; this is
     * handled inline with simple text in the composable.
     */
    data class Loaded(
        val playlistName: String,
        val tracks: List<Track>,
    ) : PlaylistDetailUiState
}
