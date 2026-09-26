package com.fadhli.sonata.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [AddToPlaylistUiState] for the "add to playlist" bottom sheet.
 * Combines the list of all playlists with which ones already contain the
 * track, exposing them as a [StateFlow<AddToPlaylistUiState>].
 *
 * Handles toggling tracks in/out of playlists (with optimistic UI updates)
 * and creating new playlists on the fly. Emits [AddToPlaylistEvent]s to
 * signal the UI to show a Snackbar (e.g. "Added to X" or "Removed from X").
 */
class AddToPlaylistViewModel(
    private val trackId: Long,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    // One-shot load of which playlists contain this track
    private val _checkedPlaylistIds = MutableStateFlow<Set<Long>>(emptySet())

    // UI state combines playlists list with the checked IDs
    val uiState: StateFlow<AddToPlaylistUiState> = combine(
        playlistRepository.playlists(),
        _checkedPlaylistIds,
        playlistRepository.playlistTrackCounts(),
    ) { playlists, checkedIds, counts ->
        AddToPlaylistUiState.Loaded(playlists, checkedIds, counts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AddToPlaylistUiState.Loading,
    )

    // Event channel for Snackbar messages (added/removed)
    private val _eventChannel = Channel<AddToPlaylistEvent>(Channel.BUFFERED)
    val events: Flow<AddToPlaylistEvent> = _eventChannel.receiveAsFlow()

    init {
        // Load the initial set of playlists containing this track (one-shot)
        viewModelScope.launch {
            _checkedPlaylistIds.value = playlistRepository.playlistIdsContaining(trackId)
        }
    }

    /**
     * Toggle a track in/out of a playlist. If the playlist is currently checked,
     * remove the track; otherwise add it. Updates local state optimistically
     * so the UI responds immediately, then notifies via [events].
     */
    fun onToggle(playlistId: Long, playlistName: String) {
        val currentSet = _checkedPlaylistIds.value
        val isCurrentlyIn = playlistId in currentSet

        // Optimistic update: show the change immediately
        _checkedPlaylistIds.value = if (isCurrentlyIn) {
            currentSet - playlistId
        } else {
            currentSet + playlistId
        }

        // Perform the database operation in the background
        viewModelScope.launch {
            if (isCurrentlyIn) {
                playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
                _eventChannel.send(AddToPlaylistEvent.Removed(playlistName))
            } else {
                playlistRepository.addTrackToPlaylist(playlistId, trackId)
                _eventChannel.send(AddToPlaylistEvent.Added(playlistName))
            }
        }
    }

    /**
     * Create a new playlist and immediately add the current track to it.
     * Ignores blank/whitespace-only names (no-op).
     */
    fun onCreateAndAdd(name: String) {
        if (name.isBlank()) return

        viewModelScope.launch {
            val newPlaylistId = playlistRepository.createPlaylist(name)
            playlistRepository.addTrackToPlaylist(newPlaylistId, trackId)

            // Add to the local checked set and emit event
            _checkedPlaylistIds.value = _checkedPlaylistIds.value + newPlaylistId
            _eventChannel.send(AddToPlaylistEvent.Added(name))
        }
    }

    class Factory(
        private val trackId: Long,
        private val playlistRepository: PlaylistRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AddToPlaylistViewModel(
                trackId = trackId,
                playlistRepository = playlistRepository,
            ) as T
        }
    }
}

/**
 * Events emitted by [AddToPlaylistViewModel] for UI notifications (Snackbars).
 */
sealed interface AddToPlaylistEvent {
    data class Added(val playlistName: String) : AddToPlaylistEvent
    data class Removed(val playlistName: String) : AddToPlaylistEvent
}
