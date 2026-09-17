package com.fadhli.sonata.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.playlist.PlaylistRepository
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
 * Seeded with [Loading] and transitions to [PlaylistDetailUiState.Loaded] on
 * the first emission from both upstream flows, avoiding a flash of wrong state
 * on cold start.
 */
class PlaylistDetailViewModel(
    private val playlistId: Long,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.playlists(),
        playlistRepository.playlistTracks(playlistId),
    ) { playlists, tracks ->
        val playlist = playlists.firstOrNull { it.id == playlistId }
        if (playlist != null) {
            PlaylistDetailUiState.Loaded(playlist.name, tracks)
        } else {
            // Not currently reachable: this screen's only entry point is
            // tapping a row on the Playlists list, and deleting a playlist
            // only happens from that same list — there's no path today
            // where this playlist disappears while its detail screen is
            // on-screen and collecting. NOT a guarantee navigation enforces,
            // though — if a future feature adds another way to delete a
            // playlist (e.g. a shortcut, multi-window), this reuses
            // Loading's spinner for "not found" with no auto-pop and no
            // error state, which would be a real stuck-screen dead end.
            // TODO: a dedicated "not found" state (and popping back to the
            // list) before any such path exists.
            PlaylistDetailUiState.Loading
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

    class Factory(
        private val playlistId: Long,
        private val playlistRepository: PlaylistRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return PlaylistDetailViewModel(
                playlistId = playlistId,
                playlistRepository = playlistRepository,
            ) as T
        }
    }
}
