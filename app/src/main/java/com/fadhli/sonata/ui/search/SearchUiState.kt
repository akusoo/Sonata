package com.fadhli.sonata.ui.search

import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track

/**
 * State of the Search screen. Distinguishes between the initial loading state
 * and the loaded state (which covers empty query, in-progress query, and
 * zero-match query — the composable tells those apart via [Loaded.query] and
 * [Loaded.results]).
 */
sealed interface SearchUiState {

    /** Loading state, before the first emission from the repositories. */
    data object Loading : SearchUiState

    /**
     * Loaded state. [query] is the current search text (possibly blank —
     * that's the resting/no-query state, not an error). [results] is always
     * empty when [query] is blank; otherwise the tracks matching [query].
     * [artistResults] and [albumResults] are similarly filtered from the
     * repository's artists and albums respectively, capped to SEARCH_GROUP_CAP.
     */
    data class Loaded(
        val query: String,
        val results: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
        val artistResults: List<Artist> = emptyList(),
        val albumResults: List<Album> = emptyList(),
    ) : SearchUiState {
        /** True when any of the three groups has a match ("no results" means all three are empty). */
        val hasResults: Boolean
            get() = results.isNotEmpty() || artistResults.isNotEmpty() || albumResults.isNotEmpty()
    }
}
