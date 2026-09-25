package com.fadhli.sonata.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.random.Random

/**
 * Drives the Album detail screen: the album row (picked from `albums()` by id,
 * the same way the Albums grid gets it), its tracks in track order, and the
 * play all / shuffle / row-tap actions.
 *
 * Loading until both flows have emitted; NotFound if no album has [albumId]
 * (including one that disappears later, e.g. its files were deleted). There is
 * no `flowOn` in the pipeline, so no dispatcher is injected.
 */
class AlbumDetailViewModel(
    private val albumId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    playbackController: PlaybackController,
    random: Random = Random.Default,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController, random)

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        mediaLibraryRepository.albums(),
        mediaLibraryRepository.tracksForAlbum(albumId),
    ) { albums, tracks ->
        val album = albums.firstOrNull { it.id == albumId }
        if (album != null) {
            AlbumDetailUiState.Loaded(album, tracks)
        } else {
            AlbumDetailUiState.NotFound
        }
    }.stateIn(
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
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AlbumDetailViewModel(albumId, mediaLibraryRepository, playbackController) as T
        }
    }
}
