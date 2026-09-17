package com.fadhli.sonata.ui.library

import com.fadhli.sonata.data.model.Track

/**
 * State of the library screen. Distinguishes between the initial loading state
 * and the loaded state (which covers both populated and empty lists).
 */
sealed interface LibraryUiState {

    /** Loading state, before the first [tracks()] emission from the repository. */
    data object Loading : LibraryUiState

    /**
     * Loaded state. Contains the full list of tracks from the library and
     * the set of favorited track IDs. An empty list indicates no tracks found;
     * this is handled inline with simple text in the composable (see Phase 3
     * roadmap item for polished empty-state design).
     *
     * [tracks] is already sorted/filtered per [sortOrder] and [favoritesOnly]
     * — see `sortAndFilterTracks` in `LibraryViewModel.kt`.
     */
    data class Loaded(
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
        val sortOrder: SortOrder = SortOrder.TITLE,
        val favoritesOnly: Boolean = false,
    ) : LibraryUiState
}
