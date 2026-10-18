package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController

/**
 * The three ways the album and artist detail screens start playback, shared so
 * both view models behave identically. Each does nothing for an empty list.
 *
 * - [playAll]: in order from the first track, shuffle turned OFF (the queue
 *   would otherwise be shuffled if the user last left shuffle on).
 * - [shuffle]: shuffle turned ON and the whole list queued, starting at the first
 *   item in shuffle order (see `PlaybackController.playQueueShuffled`: an explicit
 *   random start index would skip the shuffle slots before it).
 * - [playFrom]: the tapped row and everything after it, leaving the shuffle
 *   setting as it is (same as tapping a row in the Library).
 */
internal class DetailPlayback(
    private val playbackController: PlaybackController,
) {
    fun playAll(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playbackController.setShuffleModeEnabled(false)
        playbackController.playQueue(tracks, 0)
    }

    fun shuffle(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playbackController.playQueueShuffled(tracks)
    }

    fun playFrom(tracks: List<Track>, index: Int) {
        if (index !in tracks.indices) return
        playbackController.playQueue(tracks, index, countAsUserPick = true)
    }
}
