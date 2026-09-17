package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.db.PlaylistEntity

/**
 * State of the playlists list screen. Distinguishes between the initial loading
 * state and the loaded state (which covers both populated and empty lists).
 */
sealed interface PlaylistsUiState {

    /** Loading state, before the first [playlists()] emission from the repository. */
    data object Loading : PlaylistsUiState

    /**
     * Loaded state. Contains the list of playlists from the database.
     * An empty list indicates no playlists yet; this is handled inline as
     * a designed empty state (icon + headline + body + button) in the composable.
     */
    data class Loaded(val playlists: List<PlaylistEntity>) : PlaylistsUiState
}
