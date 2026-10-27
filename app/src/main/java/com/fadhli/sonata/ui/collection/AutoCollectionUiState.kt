package com.fadhli.sonata.ui.collection

import com.fadhli.sonata.data.model.Track

/**
 * State of an automatic collection page (i53-a): loading, or loaded with the collection's tracks (in the
 * collection's order) and the favorited track ids. An empty collection is Loaded with no tracks, never a blank screen.
 */
sealed interface AutoCollectionUiState {

    /** Loading state, before the first emission from the repositories. */
    data object Loading : AutoCollectionUiState

    /** Loaded state with the collection's tracks and the favorited track ids. */
    data class Loaded(
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long>,
    ) : AutoCollectionUiState
}
