package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track

/**
 * State of the Artist Detail screen. Distinguishes between the initial loading state,
 * loaded state with the artist, their albums, and their tracks, and the not-found state.
 */
sealed interface ArtistDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : ArtistDetailUiState

    /** Artist was not found in the repository. */
    data object NotFound : ArtistDetailUiState

    /** Loaded state with the artist, their albums, and their tracks. */
    data class Loaded(
        val artist: Artist,
        val albums: List<Album>,
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
    ) : ArtistDetailUiState
}
