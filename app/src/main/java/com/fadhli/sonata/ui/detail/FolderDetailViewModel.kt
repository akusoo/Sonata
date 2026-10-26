package com.fadhli.sonata.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * Drives the Folder detail screen (i54-b): the folder row (picked from `folders()` by id), its direct songs from
 * `tracksForFolder` (a subfolder's songs are not included), and the play all / shuffle / row-tap actions.
 *
 * Loading until all flows have emitted; NotFound if no folder has [folderId]. Derives on an injected dispatcher
 * (`flowOn`), like [GenreDetailViewModel].
 */
class FolderDetailViewModel(
    private val folderId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    favoriteRepository: FavoriteRepository,
    playbackController: PlaybackController,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule.
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController)

    val uiState: StateFlow<FolderDetailUiState> = combine(
        mediaLibraryRepository.folders(),
        mediaLibraryRepository.tracksForFolder(folderId),
        favoriteRepository.favoriteTrackIds(),
    ) { folders, tracks, favoriteTrackIds ->
        val folder = folders.firstOrNull { it.id == folderId }
        if (folder != null) {
            FolderDetailUiState.Loaded(folder = folder, tracks = tracks, favoriteTrackIds = favoriteTrackIds)
        } else {
            FolderDetailUiState.NotFound
        }
    }
        .flowOn(derivationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FolderDetailUiState.Loading,
        )

    private fun loadedTracks() = (uiState.value as? FolderDetailUiState.Loaded)?.tracks.orEmpty()

    /** Play the folder's songs in order, shuffle off. */
    fun onPlayAll() = playback.playAll(loadedTracks())

    /** Shuffle the folder's songs, starting at a random one. */
    fun onShuffle() = playback.shuffle(loadedTracks())

    /** Play from the tapped row. */
    fun onTrackClick(index: Int) = playback.playFrom(loadedTracks(), index)

    class Factory(
        private val folderId: Long,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return FolderDetailViewModel(folderId, mediaLibraryRepository, favoriteRepository, playbackController) as T
        }
    }
}
