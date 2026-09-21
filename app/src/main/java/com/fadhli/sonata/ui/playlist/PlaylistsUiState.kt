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
     *
     * [playlists] is the full list, pinned playlists included (a pinned
     * playlist stays in the list, where its control reads "unpin").
     */
    data class Loaded(val playlists: List<PlaylistEntity>) : PlaylistsUiState {

        /**
         * The pinned subset of [playlists], most recently pinned first. Derived
         * from [playlists] rather than passed in, so the two can never disagree
         * (and it stays out of `equals`). The sort is stable: playlists pinned
         * at the same instant keep [playlists]' order.
         */
        val pinned: List<PlaylistEntity> =
            playlists.filter { it.pinnedAt != null }.sortedByDescending { it.pinnedAt }
    }
}

/**
 * Whether the fixed `+ new playlist` link shows above the Lists list: only for a loaded, non-empty
 * list. The empty state has its own "New playlist" button, so no duplicate control there.
 */
internal fun shouldShowNewPlaylistLink(state: PlaylistsUiState): Boolean =
    state is PlaylistsUiState.Loaded && state.playlists.isNotEmpty()
