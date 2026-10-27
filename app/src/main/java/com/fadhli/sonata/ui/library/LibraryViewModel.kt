package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.rating.RatingRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [LibraryUiState]. Collects tracks from [MediaLibraryRepository] and
 * favorited track IDs from [FavoriteRepository], exposing them as a
 * [StateFlow<LibraryUiState>]. Manual rescans go through the shared [LibraryRescanCoordinator] (i14, i15-a).
 *
 * Seeded with [Loading] and transitions to [LibraryUiState.Loaded] on the
 * first emission from the repositories, avoiding a flash of wrong state on
 * cold start.
 */
class LibraryViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val favoriteRepository: FavoriteRepository,
    private val ratingRepository: RatingRepository,
    private val playbackController: PlaybackController,
    private val preferencesRepository: PreferencesRepository,
    private val rescanCoordinator: LibraryRescanCoordinator,
    // Overridable only so tests can pass the same TestDispatcher backing
    // MainDispatcherRule — see the flowOn call below and
    // MainDispatcherRule.kt's doc comment for why a real Dispatchers.Default
    // here would race a test's virtual-time scheduler and drop emissions.
    sortDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    // Seven inputs: past the typed 5-flow combine overloads, so the vararg overload (values in an array).
    val uiState: StateFlow<LibraryUiState> = combine(
        mediaLibraryRepository.tracks(),
        favoriteRepository.favoriteTrackIds(),
        ratingRepository.ratings(),
        preferencesRepository.sortOrder,
        preferencesRepository.favoritesOnly,
        preferencesRepository.sortDirection,
        preferencesRepository.minRating,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tracks = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favoriteIds = values[1] as Set<Long>
        @Suppress("UNCHECKED_CAST")
        val ratings = values[2] as Map<Long, Int>
        val currentSortOrder = values[3] as SortOrder
        val currentFavoritesOnly = values[4] as Boolean
        val currentSortDirection = values[5] as SortDirection
        val currentMinRating = values[6] as Int?
        LibraryUiState.Loaded(
            tracks = sortAndFilterTracks(
                tracks,
                favoriteIds,
                currentSortOrder,
                currentFavoritesOnly,
                currentSortDirection,
                ratings,
                currentMinRating,
            ),
            favoriteTrackIds = favoriteIds,
            sortOrder = currentSortOrder,
            favoritesOnly = currentFavoritesOnly,
            sortDirection = currentSortDirection,
            minRating = currentMinRating,
        ) as LibraryUiState
    }
        // Sorting/filtering is CPU work (comparator over the whole library on
        // every change), not I/O — keep it off Dispatchers.Main.immediate, same
        // reasoning as SearchViewModel's query filter (see its flowOn call).
        .flowOn(sortDispatcher)
        .combine(rescanCoordinator.isRescanning) { state, isRescanning ->
            if (state is LibraryUiState.Loaded) state.copy(isRescanning = isRescanning) else state
        }
        .stateIn(
            scope = viewModelScope,
            // WhileSubscribed, not Lazily: the upstream flows hold live
            // registrations (MediaLibraryRepository.tracks() has a
            // ContentObserver; FavoriteRepository.favoriteTrackIds() has Room
            // query listeners) that only unregister when collection actually
            // stops. Lazily would keep these registrations running for the
            // ViewModel's whole lifetime even with zero active screens
            // collecting it; WhileSubscribed(5000) tears them down shortly
            // after the last collector goes away and cheaply re-subscribes
            // on return.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibraryUiState.Loading,
        )

    /** Starts a manual library rescan (i14). Delegates to the shared coordinator, which ignores a call while one runs. */
    fun rescan() = rescanCoordinator.rescan()

    fun onToggleFavorite(trackId: Long) {
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(trackId)
        }
    }

    fun onSortOrderChange(newSortOrder: SortOrder) {
        viewModelScope.launch {
            preferencesRepository.setSortOrder(newSortOrder)
        }
    }

    fun onFavoritesOnlyChange(newFavoritesOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFavoritesOnly(newFavoritesOnly)
        }
    }

    /** Commits the Sort & Filter sheet's [draft]: sort order, direction and the favorites filter, together. */
    internal fun onApplySortFilter(draft: SortFilterDraft) {
        viewModelScope.launch {
            preferencesRepository.setSortAndFilter(draft.sortOrder, draft.direction, draft.favoritesOnly, draft.minRating)
        }
    }

    fun onPlayNextClick(index: Int) {
        val state = uiState.value
        if (state is LibraryUiState.Loaded) {
            state.tracks.getOrNull(index)?.let { track ->
                playbackController.playNext(track)
            }
        }
    }

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val ratingRepository: RatingRepository,
        private val playbackController: PlaybackController,
        private val preferencesRepository: PreferencesRepository,
        private val rescanCoordinator: LibraryRescanCoordinator,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                ratingRepository = ratingRepository,
                playbackController = playbackController,
                preferencesRepository = preferencesRepository,
                rescanCoordinator = rescanCoordinator,
            ) as T
        }
    }
}

/**
 * Filters then sorts [tracks]. Filters first: if [favoritesOnly], only IDs in [favoriteTrackIds]; if
 * [minRating] is non-null, only tracks whose rating in [ratings] is at least that (unrated tracks are
 * hidden); both together are an AND. [ratings] entries for tracks not in [tracks] are ignored.
 *
 * Every [SortOrder] breaks ties on its primary key by ascending [Track.id], so two tracks with (e.g.) the
 * same title always land in the same relative order rather than flickering between recompositions with
 * equal-but-unstable input. If [direction] is [SortDirection.REVERSED], the sort order is reversed, except
 * for [SortOrder.RATING]: there only the rated part is reversed (lowest first) and unrated tracks stay last,
 * in their unreversed order (lowercase title, then id).
 */
internal fun sortAndFilterTracks(
    tracks: List<Track>,
    favoriteTrackIds: Set<Long>,
    sortOrder: SortOrder,
    favoritesOnly: Boolean,
    direction: SortDirection = SortDirection.DEFAULT,
    ratings: Map<Long, Int> = emptyMap(),
    minRating: Int? = null,
): List<Track> {
    val filtered = tracks.filter { track ->
        (!favoritesOnly || track.id in favoriteTrackIds) &&
            (minRating == null || (ratings[track.id] ?: 0) >= minRating)
    }

    if (sortOrder == SortOrder.RATING) {
        val (rated, unrated) = filtered.partition { it.id in ratings }
        val ratedComparator = compareByDescending<Track> { ratings.getValue(it.id) }
            .thenBy { it.title.lowercase() }
            .thenBy { it.id }
        val unratedComparator = compareBy<Track> { it.title.lowercase() }.thenBy { it.id }
        val sortedRated = rated.sortedWith(
            if (direction == SortDirection.REVERSED) ratedComparator.reversed() else ratedComparator,
        )
        return sortedRated + unrated.sortedWith(unratedComparator)
    }

    val comparator = when (sortOrder) {
        SortOrder.TITLE -> compareBy<Track> { it.title.lowercase() }
        SortOrder.ARTIST -> compareBy<Track> { it.artist.lowercase() }
        SortOrder.ALBUM -> compareBy<Track> { it.album.lowercase() }
        SortOrder.DATE_ADDED -> compareByDescending<Track> { it.dateAddedSeconds }
        SortOrder.DURATION -> compareBy<Track> { it.durationMs }
        SortOrder.RATING -> error("handled above")
    }.thenBy { it.id }

    val finalComparator = if (direction == SortDirection.REVERSED) {
        comparator.reversed()
    } else {
        comparator
    }

    return filtered.sortedWith(finalComparator)
}
