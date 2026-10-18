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
            PlaylistDetailUiState.Loaded(
                playlistName = playlist.name,
                tracks = tracks,
                isPinned = playlist.pinnedAt != null,
                // Summed here, once per emission, not in the composable on every recomposition.
                totalDurationMs = tracks.sumOf { it.durationMs },
            )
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
        viewModelScope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    /**
     * Unpins the playlist.
     */
    fun onUnpin() {
        viewModelScope.launch {
            playlistRepository.unpinPlaylist(playlistId)
        }
    }

    /**
     * Plays the playlist in order from the first track. Shuffle is turned OFF first, or a
     * user who left shuffle on would get a shuffled queue from an in-order button.
     */
    fun onPlayAll() {
        val tracks = loadedTracks()
        if (tracks.isEmpty()) return
        playbackController.setShuffleModeEnabled(false)
        playbackController.playQueue(tracks, 0)
    }

    /**
     * Plays the whole playlist once in random order. Uses `playQueueShuffled`, not
     * `playQueue` at some index with shuffle on: an explicit start index would skip the
     * shuffle slots before it (see `PlaybackController.playQueueShuffled`).
     */
    fun onShuffle() {
        val tracks = loadedTracks()
        if (tracks.isEmpty()) return
        playbackController.playQueueShuffled(tracks)
    }

    /**
     * Plays from the tapped row, leaving the shuffle setting as it is (like the Library).
     */
    fun onTrackClick(index: Int) {
        val tracks = loadedTracks()
        if (index !in tracks.indices) return
        playbackController.playQueue(tracks, index, countAsUserPick = true)
    }

    private fun loadedTracks() = (uiState.value as? PlaylistDetailUiState.Loaded)?.tracks.orEmpty()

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
