package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(
        mediaLibraryRepository.tracks(),
        favoriteRepository.favoriteTrackIds(),
    ) { tracks, favoriteIds ->
        LibraryUiState.Loaded(tracks, favoriteIds) as LibraryUiState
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

    fun onToggleFavorite(trackId: Long) {
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(trackId)
        }
    }

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
            ) as T
        }
    }
}
