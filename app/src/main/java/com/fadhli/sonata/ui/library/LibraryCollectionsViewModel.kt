package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Sealed interface representing the loading/loaded state of a collection
 * (Albums or Artists) from the library.
 */
sealed interface CollectionUiState<out T> {
    /** Initial loading state, before the first emission from the repository. */
    data object Loading : CollectionUiState<Nothing>

    /** Loaded state containing a list of collection items. */
    data class Loaded<T>(val items: List<T>) : CollectionUiState<T>
}

/**
 * ViewModel for the Albums, Artists and Genres tabs in the Library screen.
 * Each collection (albums, artists) maintains its own independent loading/loaded state
 * and is only subscribed to when its state is actually collected.
 */
class LibraryCollectionsViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule, like
    // LibraryViewModel's sortDispatcher.
    private val derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    /**
     * State flow for the albums collection. Starts in Loading, transitions to
     * Loaded when the repository emits albums.
     */
    val albumsState: StateFlow<CollectionUiState<Album>> =
        // flow { emitAll(...) } so the repository is only asked for albums() once someone collects.
        toState(flow { emitAll(mediaLibraryRepository.albums()) })

    /**
     * State flow for the artists collection. Starts in Loading, transitions to
     * Loaded when the repository emits artists.
     */
    val artistsState: StateFlow<CollectionUiState<Artist>> =
        toState(flow { emitAll(mediaLibraryRepository.artists()) })

    /**
     * State flow for the genres collection (i54-a). Starts in Loading, transitions to Loaded when the
     * repository emits genres. "No genre" comes last in that list (see `deriveGenres`).
     */
    val genresState: StateFlow<CollectionUiState<Genre>> =
        toState(flow { emitAll(mediaLibraryRepository.genres()) })

    /**
     * State flow for the folders that directly hold songs (i54-b). Starts in Loading, transitions to Loaded when
     * the repository emits folders, sorted by path (see `deriveFolders`).
     */
    val foldersState: StateFlow<CollectionUiState<Folder>> =
        toState(flow { emitAll(mediaLibraryRepository.folders()) })

    // WhileSubscribed, like LibraryViewModel: the upstream holds a MediaStore ContentObserver that
    // only unregisters when collection stops. flowOn: tracks() runs on the repository's IO
    // dispatcher, but the grouping and sorting in deriveAlbums/deriveArtists happens downstream
    // of that, so without this it would run on Main.immediate (viewModelScope) on every change.
    private fun <T> toState(items: Flow<List<T>>): StateFlow<CollectionUiState<T>> =
        items
            .map<List<T>, CollectionUiState<T>> { CollectionUiState.Loaded(it) }
            .flowOn(derivationDispatcher)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CollectionUiState.Loading,
            )

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LibraryCollectionsViewModel(mediaLibraryRepository) as T
        }
    }
}
