package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.Track

/**
 * State of the Genre detail screen: loading, loaded (the genre row, its tracks and the favorited ids), or
 * not found when no genre has the route's id any more (the screen then backs out, like artist detail).
 */
sealed interface GenreDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : GenreDetailUiState

    /** No genre has the requested id. */
    data object NotFound : GenreDetailUiState

    /** Loaded state with the genre, its tracks (in `tracksForGenre` order) and the favorited track ids. */
    data class Loaded(
        val genre: Genre,
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long>,
    ) : GenreDetailUiState
}
