package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.model.Track

/**
 * State of the playlist detail screen. Distinguishes the initial loading
 * state, the loaded state (which covers both populated and empty track
 * lists), and the playlist not existing (any more).
 */
sealed interface PlaylistDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : PlaylistDetailUiState

    /**
     * Loaded state. Contains the playlist name and its ordered track list.
     * An empty track list is handled in the composable via
     * [com.fadhli.sonata.ui.common.EmptyState].
     */
    data class Loaded(
        val playlistName: String,
        val tracks: List<Track>,
        val isPinned: Boolean = false,
        val totalDurationMs: Long = 0L,
    ) : PlaylistDetailUiState

    /**
     * The playlist doesn't exist (any more): the playlists flow has emitted
     * and none of its rows is this screen's id. Distinct from [Loading],
     * which means that flow hasn't emitted yet.
     */
    data object NotFound : PlaylistDetailUiState
}
