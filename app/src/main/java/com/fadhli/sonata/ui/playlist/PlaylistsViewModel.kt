package com.fadhli.sonata.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [PlaylistsUiState]. Collects playlists from [PlaylistRepository] and
 * exposes them as a [StateFlow<PlaylistsUiState>].
 *
 * Seeded with [Loading] and transitions to [PlaylistsUiState.Loaded] on the
 * first emission from the repository, avoiding a flash of wrong state on
 * cold start.
 */
class PlaylistsViewModel(
    private val playlistRepository: PlaylistRepository,
    private val playbackController: PlaybackController,
) : ViewModel() {

    val uiState: StateFlow<PlaylistsUiState> = playlistRepository.playlists()
        .map { playlists -> PlaylistsUiState.Loaded(playlists) as PlaylistsUiState }
        .stateIn(
            scope = viewModelScope,
            // WhileSubscribed, not Lazily: the upstream flow holds a live
            // database observer registration (PlaylistRepository.playlists())
            // that only unregisters when collection actually stops. Lazily
            // would keep that registration running for the ViewModel's whole
            // lifetime even with zero active screens collecting it;
            // WhileSubscribed(5000) tears it down shortly after the last
            // collector goes away and cheaply re-subscribes on return.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlaylistsUiState.Loading,
        )

    /**
     * Creates a new playlist with the given name.
     * Ignores blank/whitespace-only names (no-op rather than creating/crashing).
     */
    fun onCreatePlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            playlistRepository.createPlaylist(name)
        }
    }

    /**
     * Renames the playlist with the given ID.
     * Ignores blank/whitespace-only names (no-op rather than updating/crashing).
     */
    fun onRenamePlaylist(playlistId: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, name)
        }
    }

    /** Pins the playlist with the given ID; it surfaces in [PlaylistsUiState.Loaded.pinned]. */
    fun onPinClick(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.pinPlaylist(playlistId)
        }
    }

    /** Unpins the playlist with the given ID; it stays in [PlaylistsUiState.Loaded.playlists]. */
    fun onUnpinClick(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.unpinPlaylist(playlistId)
        }
    }

    /**
     * Deletes the playlist with the given ID.
     */
    fun onDeletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
        }
    }

    /** The playlist's tracks in order, for the overflow sheet's meta line (count and total time). */
    fun playlistTracks(playlistId: Long): Flow<List<Track>> = playlistRepository.playlistTracks(playlistId)

    /** Plays the playlist in order from the first track (shuffle is turned off first). */
    fun onPlay(playlistId: Long) {
        viewModelScope.launch {
            val tracks = playlistRepository.playlistTracks(playlistId).first()
            if (tracks.isEmpty()) return@launch
            playbackController.setShuffleModeEnabled(false)
            playbackController.playQueue(tracks, 0)
        }
    }

    /** Plays the whole playlist once in random order. */
    fun onShuffle(playlistId: Long) {
        viewModelScope.launch {
            val tracks = playlistRepository.playlistTracks(playlistId).first()
            if (tracks.isEmpty()) return@launch
            playbackController.playQueueShuffled(tracks)
        }
    }

    class Factory(
        private val playlistRepository: PlaylistRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return PlaylistsViewModel(
                playlistRepository = playlistRepository,
                playbackController = playbackController,
            ) as T
        }
    }
}
