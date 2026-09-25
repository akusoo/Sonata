package com.fadhli.sonata.ui.library

import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import kotlinx.coroutines.flow.StateFlow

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
 * ViewModel for the Albums and Artists tabs in the Library screen.
 * Each collection (albums, artists) maintains its own independent loading/loaded state
 * and is only subscribed to when its state is actually collected.
 */
class LibraryCollectionsViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
) : ViewModel() {

    /**
     * State flow for the albums collection. Starts in Loading, transitions to
     * Loaded when the repository emits albums.
     */
    val albumsState: StateFlow<CollectionUiState<Album>>
        get() = TODO("not implemented")

    /**
     * State flow for the artists collection. Starts in Loading, transitions to
     * Loaded when the repository emits artists.
     */
    val artistsState: StateFlow<CollectionUiState<Artist>>
        get() = TODO("not implemented")
}
