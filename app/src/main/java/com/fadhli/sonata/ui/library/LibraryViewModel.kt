package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.LibraryRescanner
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.library.RescanResult
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [LibraryUiState]. Collects tracks from [MediaLibraryRepository] and
 * favorited track IDs from [FavoriteRepository], exposing them as a
 * [StateFlow<LibraryUiState>].
 *
 * Seeded with [Loading] and transitions to [LibraryUiState.Loaded] on the
 * first emission from the repositories, avoiding a flash of wrong state on
 * cold start.
 */
class LibraryViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController,
    private val preferencesRepository: PreferencesRepository,
    private val libraryRescanner: LibraryRescanner,
    // Overridable only so tests can pass the same TestDispatcher backing
    // MainDispatcherRule — see the flowOn call below and
    // MainDispatcherRule.kt's doc comment for why a real Dispatchers.Default
    // here would race a test's virtual-time scheduler and drop emissions.
    sortDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val rescanning = MutableStateFlow(false)
    private val rescanEvents = Channel<RescanResult>(Channel.BUFFERED)

    val uiState: StateFlow<LibraryUiState> = combine(
        mediaLibraryRepository.tracks(),
        favoriteRepository.favoriteTrackIds(),
        preferencesRepository.sortOrder,
        preferencesRepository.favoritesOnly,
        preferencesRepository.sortDirection,
    ) { tracks, favoriteIds, currentSortOrder, currentFavoritesOnly, currentSortDirection ->
        LibraryUiState.Loaded(
            tracks = sortAndFilterTracks(
                tracks,
                favoriteIds,
                currentSortOrder,
                currentFavoritesOnly,
                currentSortDirection,
            ),
            favoriteTrackIds = favoriteIds,
            sortOrder = currentSortOrder,
            favoritesOnly = currentFavoritesOnly,
            sortDirection = currentSortDirection,
        ) as LibraryUiState
    }
        // Sorting/filtering is CPU work (comparator over the whole library on
        // every change), not I/O — keep it off Dispatchers.Main.immediate, same
        // reasoning as SearchViewModel's query filter (see its flowOn call).
        .flowOn(sortDispatcher)
        .combine(rescanning) { state, isRescanning ->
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

    /**
     * One-shot results of [rescan] for the feedback message (i14). Not part of [uiState]: a result is an event,
     * shown once, not state that should replay on recomposition.
     */
    val rescanResults: Flow<RescanResult> = rescanEvents.receiveAsFlow()

    /**
     * Starts a manual library rescan (i14). A call while one is already running is ignored.
     * Progress is reported via [LibraryUiState.Loaded.isRescanning]; the outcome via [rescanResults].
     */
    fun rescan() {
        // Set synchronously (not inside the launched coroutine) so a second call can't slip in first.
        if (!rescanning.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                rescanEvents.send(libraryRescanner.rescan())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A scanner or storage failure must not crash the app; report it like a timeout ("try again").
                rescanEvents.send(RescanResult(pathsSent = 0, timedOut = true))
            } finally {
                rescanning.value = false
            }
        }
    }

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
            preferencesRepository.setSortAndFilter(draft.sortOrder, draft.direction, draft.favoritesOnly)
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
        private val playbackController: PlaybackController,
        private val preferencesRepository: PreferencesRepository,
        private val libraryRescanner: LibraryRescanner,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = playbackController,
                preferencesRepository = preferencesRepository,
                libraryRescanner = libraryRescanner,
            ) as T
        }
    }
}

/**
 * Sorts [tracks] per [sortOrder] and, if [favoritesOnly], filters down to
 * only those whose ID is in [favoriteTrackIds] first. Every [SortOrder]
 * breaks ties on its primary key by ascending [Track.id], so two tracks
 * with (e.g.) the same title always land in the same relative order rather
 * than flickering between recompositions with equal-but-unstable input.
 * If [direction] is [SortDirection.REVERSED], the sort order is reversed.
 */
internal fun sortAndFilterTracks(
    tracks: List<Track>,
    favoriteTrackIds: Set<Long>,
    sortOrder: SortOrder,
    favoritesOnly: Boolean,
    direction: SortDirection = SortDirection.DEFAULT,
): List<Track> {
    val filtered = if (favoritesOnly) {
        tracks.filter { it.id in favoriteTrackIds }
    } else {
        tracks
    }

    val comparator = when (sortOrder) {
        SortOrder.TITLE -> compareBy<Track> { it.title.lowercase() }
        SortOrder.ARTIST -> compareBy<Track> { it.artist.lowercase() }
        SortOrder.ALBUM -> compareBy<Track> { it.album.lowercase() }
        SortOrder.DATE_ADDED -> compareByDescending<Track> { it.dateAddedSeconds }
        SortOrder.DURATION -> compareBy<Track> { it.durationMs }
    }.thenBy { it.id }

    val finalComparator = if (direction == SortDirection.REVERSED) {
        comparator.reversed()
    } else {
        comparator
    }

    return filtered.sortedWith(finalComparator)
}
