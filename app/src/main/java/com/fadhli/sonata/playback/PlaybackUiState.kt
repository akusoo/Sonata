package com.fadhli.sonata.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/**
 * Playback state for ViewModels to collect from [PlaybackController.state],
 * per `docs/ARCHITECTURE.md`'s playback design ("`PlaybackController` ...
 * exposes playback state (current track, position, playing/paused, queue,
 * shuffle/repeat mode) as a `StateFlow`/`Flow` the ViewModels collect").
 *
 * [PlaybackUiState.DISCONNECTED] (the class's own default-argument instance)
 * is both the initial [PlaybackController.state] value and what it resets to
 * on [PlaybackController.release] — a ViewModel created before the
 * [androidx.media3.session.MediaController] finishes connecting sees this
 * rather than a crash or a silently-ignored call; see [PlaybackController]'s
 * kdoc for the full connection-lifecycle rationale.
 *
 * @property currentTrack the currently-playing/paused queue entry, or null
 *   if the queue is empty or nothing has been loaded yet.
 * @property currentMediaItemIndex [currentTrack]'s index in [queue], or
 *   [C.INDEX_UNSET] (-1) if there's no current item.
 * @property currentPositionMs playback position of [currentTrack], for a
 *   future scrub bar. Only updated on a fixed interval while playing (see
 *   [PlaybackController]) — Media3 doesn't push continuous position events.
 * @property durationMs [currentTrack]'s duration, or [C.TIME_UNSET] if not
 *   yet known (e.g. still buffering). Deliberately Media3's own sentinel
 *   rather than 0/null — callers already comparing against [C.TIME_UNSET]
 *   elsewhere in this module get one convention, and 0 remains a real
 *   ("zero-length item") possibility distinct from "unknown".
 * @property queue the full playback queue, in play order. Built from
 *   [MediaItem]/[androidx.media3.common.MediaMetadata] only — that's all a
 *   [androidx.media3.session.MediaController] actually has for items other
 *   than the current one, so entries are [QueueItem] (title/artist/album/
 *   artwork + the MediaStore track id via [MediaItem.mediaId]), not the
 *   fuller `data.model.Track` (which needs `albumId`/`artistId`/
 *   `dateAddedSeconds` this layer was never given). Screens that need full
 *   `Track` fields for a queue entry look it up from the library repository
 *   by [QueueItem.trackId] — a TODO for whichever of Now Playing/queue-view
 *   ends up needing that (`docs/ROADMAP.md` Phase 2's "Queue management
 *   UI"), not solved speculatively here.
 * @property history tracks already played this session, most recent first
 *   (up to 50). In memory only, kept by [PlaybackController]: it survives
 *   the app being backgrounded but not being killed, and resets on
 *   [PlaybackController.release]. [playerStateToUiState] leaves it empty;
 *   the controller fills it in.
 */
data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentTrack: QueueItem? = null,
    val currentMediaItemIndex: Int = C.INDEX_UNSET,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = C.TIME_UNSET,
    val queue: List<QueueItem> = emptyList(),
    val shuffleModeEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val history: List<QueueItem> = emptyList(),
) {
    companion object {
        /** The disconnected/nothing-loaded state — see the class kdoc. */
        val DISCONNECTED = PlaybackUiState()
    }
}

/**
 * One entry in [PlaybackUiState.queue] — see that property's kdoc for why
 * this is a lighter type than `data.model.Track`.
 */
data class QueueItem(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: Uri?,
) {
    companion object {
        /**
         * [MediaItem.mediaId] round-trips to the MediaStore track ID (see
         * `Track.toMediaItem`'s kdoc in `MediaItemFactory.kt`) for any item
         * built by this app. [UNKNOWN_TRACK_ID] is a defensive fallback for
         * a [MediaItem] that didn't come from there (shouldn't happen in
         * practice, but a malformed id must not crash the mapping).
         */
        internal fun from(mediaItem: MediaItem): QueueItem {
            val metadata = mediaItem.mediaMetadata
            return QueueItem(
                trackId = mediaItem.mediaId.toLongOrNull() ?: UNKNOWN_TRACK_ID,
                title = metadata.title?.toString().orEmpty(),
                artist = metadata.artist?.toString().orEmpty(),
                album = metadata.albumTitle?.toString().orEmpty(),
                artworkUri = metadata.artworkUri,
            )
        }
    }
}

internal const val UNKNOWN_TRACK_ID = -1L

/**
 * Repeat cycle exposed to the UI, decoupled from Media3's `@Player.RepeatMode`
 * `Int` constants so a cycle-repeat button can call [next] without importing
 * `androidx.media3.common.Player`.
 *
 * [next]'s order (off -> all -> one -> off) matches the common convention
 * (Spotify/most players) of offering "repeat all" before the narrower
 * "repeat one".
 */
enum class RepeatMode {
    OFF,
    ALL,
    ONE,
    ;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    fun toPlayerRepeatMode(): Int = when (this) {
        OFF -> Player.REPEAT_MODE_OFF
        ALL -> Player.REPEAT_MODE_ALL
        ONE -> Player.REPEAT_MODE_ONE
    }

    companion object {
        fun fromPlayerRepeatMode(playerRepeatMode: Int): RepeatMode = when (playerRepeatMode) {
            Player.REPEAT_MODE_ALL -> ALL
            Player.REPEAT_MODE_ONE -> ONE
            else -> OFF
        }
    }
}
