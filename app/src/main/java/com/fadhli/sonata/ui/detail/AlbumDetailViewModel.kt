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
 * Drives the Album detail screen: the album row (picked from `albums()` by id,
 * the same way the Albums grid gets it), its tracks in track order, and the
 * play all / shuffle / row-tap actions.
 *
 * Loading until both flows have emitted; NotFound if no album has [albumId]
 * (including one that disappears later, e.g. its files were deleted).
 */
class AlbumDetailViewModel(
    private val albumId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    favoriteRepository: FavoriteRepository,
    playbackController: PlaybackController,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule (like
    // LibraryViewModel's sortDispatcher).
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController)

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        mediaLibraryRepository.albums(),
        mediaLibraryRepository.tracksForAlbum(albumId),
        favoriteRepository.favoriteTrackIds(),
    ) { albums, tracks, favoriteTrackIds ->
        val album = albums.firstOrNull { it.id == albumId }
        if (album != null) {
            AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds)
        } else {
            AlbumDetailUiState.NotFound
        }
    }
        // The repository derives albums/artists and orders tracks downstream of its own IO flowOn, so
        // without this that work would run on Main.immediate (viewModelScope) on every MediaStore change.
        .flowOn(derivationDispatcher)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlbumDetailUiState.Loading,
    )

    private fun loadedTracks() = (uiState.value as? AlbumDetailUiState.Loaded)?.tracks.orEmpty()

    /** Play the album in order, shuffle off. */
    fun onPlayAll() = playback.playAll(loadedTracks())

    /** Shuffle the album, starting at a random track. */
    fun onShuffle() = playback.shuffle(loadedTracks())

    /** Play from the tapped row. */
    fun onTrackClick(index: Int) = playback.playFrom(loadedTracks(), index)

    class Factory(
        private val albumId: Long,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AlbumDetailViewModel(albumId, mediaLibraryRepository, favoriteRepository, playbackController) as T
        }
    }
}
