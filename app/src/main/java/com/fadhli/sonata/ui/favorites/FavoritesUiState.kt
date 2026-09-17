package com.fadhli.sonata.ui.favorites

import com.fadhli.sonata.data.model.Track

/**
 * State of the Favorites screen. Distinguishes between the initial loading state
 * and the loaded state (which covers both populated and empty lists).
 */
sealed interface FavoritesUiState {

    /** Loading state, before the first [favorites()] emission from the repository. */
    data object Loading : FavoritesUiState

    /**
     * Loaded state. Contains the full list of favorited tracks, most-recently-liked
     * first. An empty list indicates no favorites yet; this is handled with a
     * dedicated empty-state layout in the composable.
     */
    data class Loaded(
        val tracks: List<Track>,
    ) : FavoritesUiState
}
