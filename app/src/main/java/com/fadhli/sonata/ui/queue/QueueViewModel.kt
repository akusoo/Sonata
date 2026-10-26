package com.fadhli.sonata.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * Drives the Queue screen. Forwards [PlaybackController.state] as-is (no `QueueUiState` wrapper:
 * [PlaybackUiState] already carries `queue`, `currentMediaItemIndex` and `currentTrack`). The one bit of
 * logic is [onHistoryItemClick]: history holds [QueueItem]s, so replaying needs the full [Track] from
 * the library.
 */
class QueueViewModel(
    private val playbackController: PlaybackController,
    private val mediaLibraryRepository: MediaLibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<PlaybackUiState> = playbackController.state

    /** Jumps playback to the tapped queue item. */
    fun onQueueItemClick(index: Int) = playbackController.skipToQueueItem(index)

    /** Moves the queue item at [from] to [to] (drag-to-reorder drop). */
    fun onReorder(from: Int, to: Int) = playbackController.moveQueueItem(from, to)

    /** Removes the queue item at [index]. */
    fun onRemove(index: Int) = playbackController.removeFromQueue(index)

    /** Removes every item except the current one, which keeps playing (the clear-queue dialog's confirm). */
    fun onClear() = playbackController.clearQueue()

    /** Replays the tapped HISTORY row; a track that has left the library (file deleted) is a no-op. */
    fun onHistoryItemClick(item: QueueItem) {
        viewModelScope.launch {
            val track = mediaLibraryRepository.allTracks().firstOrNull()?.firstOrNull { it.id == item.trackId } ?: return@launch
            playbackController.replayTrack(track)
        }
    }

    class Factory(
        private val playbackController: PlaybackController,
        private val mediaLibraryRepository: MediaLibraryRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return QueueViewModel(playbackController, mediaLibraryRepository) as T
        }
    }
}
