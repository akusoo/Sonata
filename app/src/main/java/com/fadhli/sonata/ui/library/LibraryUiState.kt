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
     * the set of favorited track IDs. An empty list is handled in the
     * composable via [com.fadhli.sonata.ui.common.EmptyState], branched on
     * [favoritesOnly] — genuinely no tracks on the device vs. the
     * favorites-only filter matching nothing.
     *
     * [tracks] is already sorted/filtered per [sortOrder], [sortDirection],
     * [favoritesOnly] and [minRating] — see `sortAndFilterTracks` in `LibraryViewModel.kt`.
     */
    data class Loaded(
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long> = emptySet(),
        val sortOrder: SortOrder = SortOrder.TITLE,
        val favoritesOnly: Boolean = false,
        val sortDirection: SortDirection = SortDirection.DEFAULT,
        /** The minimum-rating filter (i66-b): null when off, otherwise 1 to 5 stars. */
        val minRating: Int? = null,
        /** True while a manual rescan (i14) is running; drives the disabled rescan actions. */
        val isRescanning: Boolean = false,
    ) : LibraryUiState
}
