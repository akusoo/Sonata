package com.fadhli.sonata.playback

import androidx.media3.common.Player

/**
 * Translates a Media3 [Player] snapshot (as seen through a
 * [androidx.media3.session.MediaController]) into a [PlaybackUiState].
 *
 * Pulled out as a pure function taking the [Player] *interface* — same
 * reasoning as `TaskRemovedPolicy.shouldStopOnTaskRemoved` — so this mapping
 * is unit-testable with a mocked [Player] on the plain JVM classpath,
 * without Robolectric or a real [androidx.media3.session.MediaController].
 *
 * Rebuilds the full [PlaybackUiState.queue] from every item currently in the
 * player's timeline, which is only worth doing when the queue itself may
 * have changed (a Media3 event, not a position tick) — [PlaybackController]
 * calls this from its [androidx.media3.common.Player.Listener], not from its
 * position-polling loop, to avoid re-walking the whole queue twice a second
 * for a field (`currentPositionMs`) that ticking already updates directly.
 */
internal fun playerStateToUiState(player: Player, isConnected: Boolean): PlaybackUiState {
    val queue = (0 until player.mediaItemCount).map { index -> QueueItem.from(player.getMediaItemAt(index)) }
    val currentTrack = player.currentMediaItem?.let { QueueItem.from(it) }

    return PlaybackUiState(
        isConnected = isConnected,
        currentTrack = currentTrack,
        currentMediaItemIndex = player.currentMediaItemIndex,
        isPlaying = player.isPlaying,
        currentPositionMs = player.currentPosition,
        durationMs = player.duration,
        queue = queue,
        shuffleModeEnabled = player.shuffleModeEnabled,
        repeatMode = RepeatMode.fromPlayerRepeatMode(player.repeatMode),
    )
}
