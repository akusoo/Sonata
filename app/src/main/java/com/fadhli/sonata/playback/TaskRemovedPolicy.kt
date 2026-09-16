package com.fadhli.sonata.playback

import androidx.media3.common.Player

/**
 * Whether [PlaybackService.onTaskRemoved] should tear the service down.
 *
 * Pulled out as a pure function taking the [Player] *interface* (not the
 * concrete `ExoPlayer`) so this — previously buggy, see the
 * [Player.STATE_ENDED] case below — condition has a regression test that
 * doesn't need Robolectric or a real player instance, per
 * `docs/CONVENTIONS.md`.
 *
 * Stop when nothing is actively playing: no player, playback not set to
 * play, an empty queue, or a queue that already ran to completion. That
 * last case needs its own check — a finished queue still reports
 * `playWhenReady == true` and a non-empty `mediaItemCount`, a known gap in
 * Media3's own sample (see https://github.com/androidx/media/issues/1219)
 * — otherwise a finished queue leaves the foreground service/notification
 * stranded after the task is swiped away. Otherwise (something is actively
 * playing), keep the service running so playback and its notification
 * survive the task being swiped from recents.
 */
internal fun shouldStopOnTaskRemoved(player: Player?): Boolean =
    player == null ||
        !player.playWhenReady ||
        player.mediaItemCount == 0 ||
        player.playbackState == Player.STATE_ENDED
