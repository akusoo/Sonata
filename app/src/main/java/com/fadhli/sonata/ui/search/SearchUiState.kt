package com.fadhli.sonata.ui.search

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
     */
    data class Loaded(
        val query: String,
        val results: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
    ) : SearchUiState
}
