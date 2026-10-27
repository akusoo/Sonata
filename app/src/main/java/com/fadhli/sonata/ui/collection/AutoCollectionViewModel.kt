package com.fadhli.sonata.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.collections.selectNeverPlayed
import com.fadhli.sonata.data.collections.selectRecentlyAdded
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playcount.MOST_PLAYED_PAGE_LIMIT
import com.fadhli.sonata.data.playcount.PlayCountRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Drives one automatic collection page (i53-a): [kind] picks the track source and the order, the favorited ids come
 * from [FavoriteRepository]. "Recently added" derives from the library ([MediaLibraryRepository.tracks] through
 * `selectRecentlyAdded`); "most played" is [PlayCountRepository.mostPlayed] at [com.fadhli.sonata.data.playcount.MOST_PLAYED_PAGE_LIMIT].
 * "Never played" (i53-b) is the library minus the LISTENED track ids ([ListenRepository.listenedTrackIds], #52) through
 * `selectNeverPlayed`; tap counts are never read for it.
 *
 * Re-emits when its source changes. Derives on [derivationDispatcher] (`flowOn`), like [com.fadhli.sonata.ui.detail.FolderDetailViewModel].
 */
class AutoCollectionViewModel(
    private val kind: AutoCollection,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val playCountRepository: PlayCountRepository,
    private val favoriteRepository: FavoriteRepository,
    // The listened-only track ids (#52) feed NEVER_PLAYED. Tap counts are never read for it.
    private val listenRepository: ListenRepository,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule.
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val source: Flow<List<Track>> = when (kind) {
        AutoCollection.RECENTLY_ADDED -> mediaLibraryRepository.tracks().map { selectRecentlyAdded(it) }
        AutoCollection.NEVER_PLAYED -> combine(
            mediaLibraryRepository.tracks(),
            listenRepository.listenedTrackIds().map { it.toSet() }.distinctUntilChanged(),
        ) { tracks, listenedTrackIds -> selectNeverPlayed(tracks, listenedTrackIds) }
        AutoCollection.MOST_PLAYED -> playCountRepository.mostPlayed(MOST_PLAYED_PAGE_LIMIT)
    }

    val uiState: StateFlow<AutoCollectionUiState> = combine(
        source,
        favoriteRepository.favoriteTrackIds(),
    ) { tracks, favoriteTrackIds ->
        AutoCollectionUiState.Loaded(tracks = tracks, favoriteTrackIds = favoriteTrackIds)
    }
        .flowOn(derivationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AutoCollectionUiState.Loading,
        )

    class Factory(
        private val kind: AutoCollection,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val playCountRepository: PlayCountRepository,
        private val favoriteRepository: FavoriteRepository,
        private val listenRepository: ListenRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AutoCollectionViewModel(
                kind,
                mediaLibraryRepository,
                playCountRepository,
                favoriteRepository,
                listenRepository,
            ) as T
        }
    }
}
