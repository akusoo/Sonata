package com.fadhli.sonata.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.playcount.PlayCountRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow

/**
 * Drives one automatic collection page (i53-a): [kind] picks the track source and the order, the favorited ids come
 * from [FavoriteRepository]. "Recently added" derives from the library ([MediaLibraryRepository.tracks] through
 * `selectRecentlyAdded`); "most played" is [PlayCountRepository.mostPlayed] at [com.fadhli.sonata.data.playcount.MOST_PLAYED_PAGE_LIMIT].
 *
 * Re-emits when its source changes. Derives on [derivationDispatcher] (`flowOn`), like [com.fadhli.sonata.ui.detail.FolderDetailViewModel].
 *
 * STUB (i53-a contract, tests-first): the constructor and [Factory] are the contract. [uiState] is not implemented yet.
 */
class AutoCollectionViewModel(
    private val kind: AutoCollection,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val playCountRepository: PlayCountRepository,
    private val favoriteRepository: FavoriteRepository,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule.
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    val uiState: StateFlow<AutoCollectionUiState> =
        TODO("i53-a: AutoCollectionViewModel.uiState is not implemented yet")

    class Factory(
        private val kind: AutoCollection,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val playCountRepository: PlayCountRepository,
        private val favoriteRepository: FavoriteRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AutoCollectionViewModel(kind, mediaLibraryRepository, playCountRepository, favoriteRepository) as T
        }
    }
}
