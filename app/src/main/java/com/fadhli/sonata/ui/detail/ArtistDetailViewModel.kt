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
 * Drives the Artist detail screen: the artist row (picked from `artists()` by
 * id), the artist's albums for the strip (`albums()` filtered to
 * holding at least one of the artist's tracks, in the repository's title order), the
 * artist's tracks grouped by album, and the play all / shuffle / row-tap actions.
 *
 * Note (3c-14): the strip is every album with a track by this artist, collaborations
 * included, so a compilation or shared album now shows for each artist on it (it used to show
 * only for the album's first-track artist).
 *
 * Loading until all flows have emitted; NotFound if no artist has [artistId].

 */
class ArtistDetailViewModel(
    private val artistId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    favoriteRepository: FavoriteRepository,
    playbackController: PlaybackController,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule (like
    // LibraryViewModel's sortDispatcher).
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController)

    val uiState: StateFlow<ArtistDetailUiState> = combine(
        mediaLibraryRepository.artists(),
        mediaLibraryRepository.albums(),
        mediaLibraryRepository.tracksForArtist(artistId),
        favoriteRepository.favoriteTrackIds(),
    ) { artists, albums, tracks, favoriteTrackIds ->
        val artist = artists.firstOrNull { it.id == artistId }
        if (artist != null) {
            val albumIds = tracks.mapTo(HashSet()) { it.albumId }
            ArtistDetailUiState.Loaded(
                artist = artist,
                albums = albums.filter { it.id in albumIds },
                tracks = tracks,
                favoriteTrackIds = favoriteTrackIds,
            )
        } else {
            ArtistDetailUiState.NotFound
        }
    }
        // The repository derives albums/artists and orders tracks downstream of its own IO flowOn, so
        // without this that work would run on Main.immediate (viewModelScope) on every MediaStore change.
        .flowOn(derivationDispatcher)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArtistDetailUiState.Loading,
    )

    private fun loadedTracks() = (uiState.value as? ArtistDetailUiState.Loaded)?.tracks.orEmpty()

    /** Play the artist's tracks in order, shuffle off. */
    fun onPlayAll() = playback.playAll(loadedTracks())

    /** Shuffle the artist's tracks, starting at a random one. */
    fun onShuffle() = playback.shuffle(loadedTracks())

    /** Play from the tapped row. */
    fun onTrackClick(index: Int) = playback.playFrom(loadedTracks(), index)

    class Factory(
        private val artistId: Long,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return ArtistDetailViewModel(artistId, mediaLibraryRepository, favoriteRepository, playbackController) as T
        }
    }
}
