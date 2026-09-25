package com.fadhli.sonata.playback

import androidx.media3.common.Player

/** The controller keeps at most this many played tracks; older ones fall off the end. */
internal const val HISTORY_CAP = 50

/**
 * The history after a media-item transition, most recent first.
 *
 * [outgoing] is the track that just stopped being current, [incoming] the one that
 * replaced it (null when the queue ran out or was emptied), [reason] one of
 * `Player.MEDIA_ITEM_TRANSITION_REASON_*`. Nothing is added when there was no
 * outgoing track (first load into an empty player), or when the transition is a
 * repeat loop or lands on the same track again (repeat-one, or a list that restarts
 * the same track), so the same song does not fill the list. Every other move on
 * counts as "played and moved on": auto-advance, skip, tapping a queue row, a
 * new list replacing the queue, or the current item being removed.
 */
internal fun pushHistory(
    history: List<QueueItem>,
    outgoing: QueueItem?,
    incoming: QueueItem?,
    reason: Int,
    cap: Int = HISTORY_CAP,
): List<QueueItem> {
    if (outgoing == null) return history
    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return history
    if (incoming != null && incoming.trackId == outgoing.trackId) return history
    return (listOf(outgoing) + history).take(cap)
}
