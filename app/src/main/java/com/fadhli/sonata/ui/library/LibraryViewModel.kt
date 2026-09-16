package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Drives [LibraryUiState]. Collects tracks from [MediaLibraryRepository] and
 * exposes them as a [StateFlow<LibraryUiState>].
 *
 * Seeded with [Loading] and transitions to [LibraryUiState.Loaded] on the
 * first emission from the repository, avoiding a flash of wrong state on
 * cold start.
 */
class LibraryViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = mediaLibraryRepository.tracks()
        .map { tracks -> LibraryUiState.Loaded(tracks) as LibraryUiState }
        .stateIn(
            scope = viewModelScope,
            // WhileSubscribed, not Lazily: the upstream flow holds a live
            // ContentObserver registration (MediaLibraryRepository.tracks())
            // that only unregisters when collection actually stops. Lazily
            // would keep that registration (and any re-query it triggers)
            // running for the ViewModel's whole lifetime even with zero
            // active screens collecting it; WhileSubscribed(5000) tears it
            // down shortly after the last collector goes away and cheaply
            // re-subscribes on return.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibraryUiState.Loading,
        )

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
            ) as T
        }
    }
}
