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
 * Drives the Genre detail screen: the genre row (picked from `genres()` by id, so the "No genre" entry is
 * found the same way), its tracks from `tracksForGenre`, and the play all / shuffle / row-tap actions.
 *
 * Loading until all flows have emitted; NotFound if no genre has [genreId]. Derives on an injected
 * dispatcher (`flowOn`), like [ArtistDetailViewModel].
 */
class GenreDetailViewModel(
    private val genreId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    favoriteRepository: FavoriteRepository,
    playbackController: PlaybackController,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule.
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController)

    val uiState: StateFlow<GenreDetailUiState> = combine(
        mediaLibraryRepository.genres(),
        mediaLibraryRepository.tracksForGenre(genreId),
        favoriteRepository.favoriteTrackIds(),
    ) { genres, tracks, favoriteTrackIds ->
        val genre = genres.firstOrNull { it.id == genreId }
        if (genre != null) {
            GenreDetailUiState.Loaded(genre = genre, tracks = tracks, favoriteTrackIds = favoriteTrackIds)
        } else {
            GenreDetailUiState.NotFound
        }
    }
        .flowOn(derivationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GenreDetailUiState.Loading,
        )

    private fun loadedTracks() = (uiState.value as? GenreDetailUiState.Loaded)?.tracks.orEmpty()

    /** Play the genre's tracks in order, shuffle off. */
    fun onPlayAll() = playback.playAll(loadedTracks())

    /** Shuffle the genre's tracks, starting at a random one. */
    fun onShuffle() = playback.shuffle(loadedTracks())

    /** Play from the tapped row. */
    fun onTrackClick(index: Int) = playback.playFrom(loadedTracks(), index)

    class Factory(
        private val genreId: Long,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return GenreDetailViewModel(genreId, mediaLibraryRepository, favoriteRepository, playbackController) as T
        }
    }
}
