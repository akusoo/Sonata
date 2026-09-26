package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.db.PlaylistEntity

/**
 * State of the add-to-playlist bottom sheet. Distinguishes between loading
 * and loaded states.
 */
sealed interface AddToPlaylistUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : AddToPlaylistUiState

    /**
     * Loaded state. Contains the list of all playlists and which ones
     * currently contain the track being added to/removed from.
     */
    data class Loaded(
        val playlists: List<PlaylistEntity>,
        val checkedPlaylistIds: Set<Long>,
        /** Tracks per playlist id; a playlist that is not in the map has none. */
        val trackCounts: Map<Long, Int> = emptyMap(),
    ) : AddToPlaylistUiState
}
