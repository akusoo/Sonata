package com.fadhli.sonata.playback

import androidx.media3.common.C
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
    val windowIndices = windowIndicesInPlayOrder(player)
    val queue = windowIndices.map { index -> QueueItem.from(player.getMediaItemAt(index)) }
    val currentTrack = player.currentMediaItem?.let { QueueItem.from(it) }

    return PlaybackUiState(
        isConnected = isConnected,
        currentTrack = currentTrack,
        // Translated into queue's own index space (play order), not
        // Player.currentMediaItemIndex's raw physical index -- see
        // windowIndicesInPlayOrder's kdoc. indexOf() falls back to -1
        // (== C.INDEX_UNSET) when currentMediaItemIndex is C.INDEX_UNSET,
        // since that sentinel never appears in windowIndices.
        currentMediaItemIndex = windowIndices.indexOf(player.currentMediaItemIndex),
        isPlaying = player.isPlaying,
        currentPositionMs = player.currentPosition,
        durationMs = player.duration,
        queue = queue,
        shuffleModeEnabled = player.shuffleModeEnabled,
        repeatMode = RepeatMode.fromPlayerRepeatMode(player.repeatMode),
    )
}

/**
 * Physical/window indices, in *actual play order* -- what skip-next will
 * actually play next, not just window insertion order.
 *
 * [Player.getMediaItemAt]/[Player.mediaItemCount] walk the [Player]'s
 * [androidx.media3.common.Timeline] windows in fixed insertion order; they
 * never follow shuffle order, and [Player.currentMediaItemIndex] stays a
 * physical/insertion-order index too. So `0 until mediaItemCount` is only
 * play order when [Player.shuffleModeEnabled] is false. When shuffle is on,
 * this walks the shuffle order instead, via
 * [androidx.media3.common.Timeline.getFirstWindowIndex]/
 * [androidx.media3.common.Timeline.getNextWindowIndex] (both with
 * `shuffleModeEnabled = true`) until [C.INDEX_UNSET] -- the same traversal
 * Media3 itself uses internally for `seekToNext()`/`seekToPrevious()`.
 *
 * [PlaybackUiState.queue] and [PlaybackUiState.currentMediaItemIndex] are
 * both built from this list's *position*, not its raw values -- so
 * everything downstream (a queue screen's row order/highlight) speaks play
 * order consistently. [PlaybackController]'s queue-mutation methods
 * (`moveQueueItem`/`removeFromQueue`/`skipToQueueItem`) call this same
 * function to translate a play-order index back into the physical window
 * index Media3's `MediaController` APIs actually require (those operate on
 * window/insertion-order indices regardless of shuffle, same as
 * [Player.getMediaItemAt] itself) -- the mapping stays in exactly one place
 * so the two sides can't drift apart.
 */
internal fun windowIndicesInPlayOrder(player: Player): List<Int> {
    if (player.mediaItemCount == 0) return emptyList()
    if (!player.shuffleModeEnabled) {
        return (0 until player.mediaItemCount).toList()
    }

    val timeline = player.currentTimeline
    val windowIndices = mutableListOf<Int>()
    var windowIndex = timeline.getFirstWindowIndex(true)
    while (windowIndex != C.INDEX_UNSET) {
        windowIndices += windowIndex
        windowIndex = timeline.getNextWindowIndex(windowIndex, Player.REPEAT_MODE_OFF, true)
    }
    return windowIndices
}
