package com.fadhli.sonata.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [PlaylistDetailUiState]. Combines playlist metadata (name) from
 * [PlaylistRepository.playlists()] with ordered tracks from
 * [PlaylistRepository.playlistTracks()], exposing them as a
 * [StateFlow<PlaylistDetailUiState>].
 *
 * Seeded with [PlaylistDetailUiState.Loading] and transitions on the first
 * emission from both upstream flows: to [PlaylistDetailUiState.Loaded] when
 * the playlists list contains [playlistId], to [PlaylistDetailUiState.NotFound]
 * when it doesn't — including later, if the playlist is deleted while this
 * screen is collecting. There is no `flowOn` in the pipeline, so no dispatcher
 * is injected.
 */
class PlaylistDetailViewModel(
    private val playlistId: Long,
    private val playlistRepository: PlaylistRepository,
    private val playbackController: PlaybackController,
) : ViewModel() {

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.playlists(),
        playlistRepository.playlistTracks(playlistId),
    ) { playlists, tracks ->
        val playlist = playlists.firstOrNull { it.id == playlistId }
        if (playlist != null) {
            PlaylistDetailUiState.Loaded(playlist.name, tracks)
        } else {
            // combine has emitted, so the playlists flow has too: this is
            // "loaded, no such playlist", not "not loaded yet".
            PlaylistDetailUiState.NotFound
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlaylistDetailUiState.Loading,
    )

    /**
     * Reorders a track within the playlist. Called by the UI after drag-to-reorder
     * completes, with the new index.
     */
    fun onReorder(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.reorderTrack(playlistId, fromIndex, toIndex)
        }
    }

    /**
     * Removes a track from the playlist.
     */
    fun onRemove(trackId: Long) {
        TODO("not implemented")
    }

    /**
     * Unpins the playlist.
     */
    fun onUnpin() {
        TODO("not implemented")
    }

    /**
     * Starts playback of all tracks in the playlist from the beginning.
     */
    fun onPlayAll() {
        TODO("not implemented")
    }

    /**
     * Starts shuffled playback of all tracks in the playlist.
     */
    fun onShuffle() {
        TODO("not implemented")
    }

    /**
     * Starts playback of the track at the given index.
     */
    fun onTrackClick(index: Int) {
        TODO("not implemented")
    }

    class Factory(
        private val playlistId: Long,
        private val playlistRepository: PlaylistRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return PlaylistDetailViewModel(
                playlistId = playlistId,
                playlistRepository = playlistRepository,
                playbackController = playbackController,
            ) as T
        }
    }
}
