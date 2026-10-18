package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Track

/**
 * State of the Album Detail screen. Distinguishes between the initial loading state,
 * loaded state with the album and its tracks, and the not-found state.
 */
sealed interface AlbumDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : AlbumDetailUiState

    /** Album was not found in the repository. */
    data object NotFound : AlbumDetailUiState

    /** Loaded state with the album and its tracks. */
    data class Loaded(
        val album: Album,
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
    ) : AlbumDetailUiState
}
