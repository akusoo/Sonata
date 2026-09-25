package com.fadhli.sonata.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * Drives the Queue screen. Pure forwarder over [PlaybackController.state] —
 * no `QueueUiState` wrapper, because [PlaybackUiState] already carries
 * everything this screen needs (`queue`, `currentMediaItemIndex`,
 * `currentTrack`); a wrapper type here would just rename the same fields,
 * which is the premature abstraction `docs/CONVENTIONS.md` says to skip.
 * Same shape as [com.fadhli.sonata.ui.nowplaying.NowPlayingViewModel] minus
 * the favorite-flow combination that screen needs and this one doesn't —
 * this one is pure forwarding with no branching, so per
 * `docs/CONVENTIONS.md`'s TDD exception for UI-only/no-logic code, it has no
 * dedicated test.
 */
class QueueViewModel(
    private val playbackController: PlaybackController,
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

    class Factory(
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return QueueViewModel(playbackController) as T
        }
    }
}
