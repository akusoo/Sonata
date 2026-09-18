package com.fadhli.sonata.playback

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.fadhli.sonata.data.model.Track
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The single source of truth UI reads playback state from, per
 * `docs/ARCHITECTURE.md`: "UI never talks to `ExoPlayer` directly.
 * `PlaybackController` binds to the service via `MediaController` and
 * exposes playback state ... as a `StateFlow`/`Flow` the ViewModels
 * collect." No composable or ViewModel should hold a
 * [androidx.media3.session.MediaController]/[androidx.media3.common.Player]
 * reference of its own — everything goes through [state] and the transport
 * methods below.
 *
 * ### Connection lifecycle
 *
 * [MediaController.Builder.buildAsync] is asynchronous (a
 * [com.google.common.util.concurrent.ListenableFuture]) — [connect] doesn't
 * block, so a ViewModel constructed (and starting to collect [state])
 * before the controller has actually bound to [PlaybackService] is the
 * normal case, not an edge case. That's handled by:
 *  - [state] starting at [PlaybackUiState.DISCONNECTED]
 *    (`isConnected = false`), so a collector can gate transport controls
 *    (e.g. disable the play button) on that flag rather than ever seeing a
 *    null/undefined state.
 *  - every transport method (`play`, `seekTo`, `playQueue`, ...) no-oping
 *    safely — not throwing — if called before [controller] is set, per this
 *    task's brief ("don't crash or silently drop calls"). "Silently" is the
 *    operative word: because [isConnected] is visible in [state], a caller
 *    that actually checks it (as the eventual Now Playing/mini-player
 *    ViewModels are expected to, e.g. to disable transport buttons pre­
 *    connect) never hits the no-op path in the first place. Queuing calls
 *    made during the connect window and replaying them once bound was
 *    considered and rejected for now — it adds real complexity (ordering,
 *    de-duplicating a rapid double-tap) for a window that's normally a few
 *    milliseconds; revisit if real-device testing shows it's actually
 *    needed.
 *
 * [connect] must be called once before use (not from `init` — callers
 * decide when binding should happen, e.g. an `Application`-scoped instance
 * connecting once at process start) and [release] when this controller's
 * owner is done with it, to release the [MediaController]/future pair and
 * avoid leaking the service binding. Both are idempotent-safe to call
 * multiple times.
 *
 * ### Position updates
 *
 * Media3 doesn't push a continuous position stream — [Player.Listener] only
 * fires on discrete events (transition, state change, ...). A scrub bar
 * needs [PlaybackUiState.currentPositionMs] moving while playing, so this
 * class polls [MediaController.getCurrentPosition] on a fixed interval
 * ([POSITION_UPDATE_INTERVAL_MS]) *only while [Player.isPlaying]* — the
 * ticker starts/stops with play state rather than running unconditionally,
 * and each tick patches just the position/duration fields via
 * [MutableStateFlow.update] rather than rebuilding [PlaybackUiState.queue]
 * (that only happens from [playerListener], on an actual Media3 event) —
 * per `docs/ARCHITECTURE.md`'s performance rules, no reason to re-walk a
 * queue of `MediaItem`s twice a second for a field ticking doesn't change.
 *
 * ### Untestable-headlessly parts
 *
 * [connect]/[release] and the [Player.Listener] wiring need a real,
 * running [PlaybackService] bound through Android's actual service-binding
 * machinery — there's no plain-JVM-mockable seam for
 * `MediaController.Builder(...).buildAsync()` itself, so this class's own
 * unit tests stop at its constructor/initial-state contract. The state
 * *mapping* logic (Media3 [Player] snapshot -> [PlaybackUiState]) is pulled
 * out into [playerStateToUiState] specifically so that part doesn't share
 * this limitation — see its kdoc. Connection success/failure, the
 * notification/lockscreen controls actually reflecting [state], and
 * behavior across process death/audio-focus loss/backgrounding all need
 * real-device verification.
 *
 * Manual constructor injection, no DI framework, per `docs/CONVENTIONS.md`.
 */
class PlaybackController(
    private val context: Context,
    // Media3's MediaController must be built and driven from a single
    // Looper-bound thread — the main thread in production. Overridable so
    // a future test could supply a test dispatcher; today's tests don't
    // exercise anything scheduled on this scope (see the class kdoc), so
    // this default is exercised by production code only.
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState.DISCONNECTED)

    /** Current playback state. See the class kdoc for the connection-lifecycle contract. */
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                    // A seekTo() while paused (no EVENT_IS_PLAYING_CHANGED,
                    // and the position ticker is off) would otherwise leave
                    // currentPositionMs stale in `state` until playback
                    // resumes — this is the event Media3 fires for a seek.
                    Player.EVENT_POSITION_DISCONTINUITY,
                )
            ) {
                _state.value = playerStateToUiState(player, isConnected = true)
            }
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                restartPositionTicker(player.isPlaying)
            }
        }
    }

    /** Binds a [MediaController] to [PlaybackService]. Safe to call more than once. */
    fun connect() {
        if (controllerFuture != null) return

        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                // Guards the "only the current connect() attempt can win"
                // invariant explicitly, rather than relying solely on Guava's
                // cancellation semantics plus every caller staying on one
                // Looper-bound thread (true today, not enforced by the type
                // system) — cheap insurance against a stale future from a
                // superseded connect()/release()/connect() sequence ever
                // resurrecting a released controller.
                if (controllerFuture !== future) return@addListener

                val connected = try {
                    future.get()
                } catch (error: Exception) {
                    // CancellationException (release() during connect) or
                    // ExecutionException (service failed to bind) — either
                    // way, leave state at DISCONNECTED rather than crash.
                    Log.w(TAG, "MediaController connection failed", error)
                    null
                }
                if (connected == null) return@addListener

                controller = connected
                connected.addListener(playerListener)
                _state.value = playerStateToUiState(connected, isConnected = true)
                restartPositionTicker(connected.isPlaying)
            },
            MoreExecutors.directExecutor(),
        )
    }

    /** Releases the bound [MediaController] and resets [state] to [PlaybackUiState.DISCONNECTED]. */
    fun release() {
        positionTickerJob?.cancel()
        positionTickerJob = null
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _state.value = PlaybackUiState.DISCONNECTED
    }

    /**
     * Builds a queue from [tracks] (via [Track.toMediaItem]) and starts
     * playback at [startIndex]. This — not each screen keeping its own
     * ordering — is how a playlist/library screen hands off "what plays
     * next" to the controller, per `docs/ARCHITECTURE.md`'s queue design.
     * No-ops if [tracks] is empty or the controller isn't connected yet.
     */
    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        val mediaController = controller ?: return
        if (tracks.isEmpty()) return
        val clampedIndex = clampQueueStartIndex(tracks, startIndex)
        mediaController.setMediaItems(tracks.map { it.toMediaItem() }, clampedIndex, C.TIME_UNSET)
        mediaController.prepare()
        mediaController.play()
    }

    fun play() {
        controller?.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) mediaController.pause() else mediaController.play()
    }

    /** Skips to the next queue item, respecting the current repeat mode (Media3's `seekToNext`). */
    fun skipToNext() {
        controller?.seekToNext()
    }

    /** Skips to the previous queue item / restarts the current one (Media3's `seekToPrevious`). */
    fun skipToPrevious() {
        controller?.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun setShuffleModeEnabled(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    /** Advances repeat mode per [RepeatMode.next] (off -> all -> one -> off). */
    fun cycleRepeatMode() {
        val mediaController = controller ?: return
        val current = RepeatMode.fromPlayerRepeatMode(mediaController.repeatMode)
        mediaController.repeatMode = current.next().toPlayerRepeatMode()
    }

    /**
     * Moves the queue item at play-order [from] to play-order [to] (the same
     * index space as [PlaybackUiState.queue]) — translated to Media3's
     * physical window indices via [windowIndicesInPlayOrder] before calling
     * `moveMediaItem`, since that API (like [Player.getMediaItemAt]) ignores
     * shuffle order. No-ops if either index is out of bounds.
     */
    fun moveQueueItem(from: Int, to: Int) {
        val mediaController = controller ?: return
        val windowIndices = windowIndicesInPlayOrder(mediaController)
        if (!isValidMoveIndices(from, to, windowIndices.size)) return
        mediaController.moveMediaItem(windowIndices[from], windowIndices[to])
    }

    /**
     * Removes the queue item at play-order [index] (see [moveQueueItem]'s
     * kdoc for the play-order/physical-index translation). No-ops if the
     * index is out of bounds.
     */
    fun removeFromQueue(index: Int) {
        val mediaController = controller ?: return
        val windowIndices = windowIndicesInPlayOrder(mediaController)
        if (!isValidQueueIndex(index, windowIndices.size)) return
        mediaController.removeMediaItem(windowIndices[index])
    }

    /**
     * Jumps playback to the queue item at play-order [index] (see
     * [moveQueueItem]'s kdoc for the play-order/physical-index translation).
     * No-ops if the index is out of bounds.
     */
    fun skipToQueueItem(index: Int) {
        val mediaController = controller ?: return
        val windowIndices = windowIndicesInPlayOrder(mediaController)
        if (!isValidQueueIndex(index, windowIndices.size)) return
        mediaController.seekTo(windowIndices[index], 0L)
    }

    /**
     * Inserts [track] to play right after the current item, per
     * `docs/ARCHITECTURE.md`'s queue design. If nothing is loaded yet, starts
     * a fresh queue with just [track] instead (there's no "after" to insert
     * into). No-ops if the controller isn't connected yet.
     */
    fun playNext(track: Track) {
        val mediaController = controller ?: return
        if (mediaController.mediaItemCount == 0) {
            playQueue(listOf(track))
            return
        }
        val insertIndex = playNextInsertIndex(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)
        mediaController.addMediaItem(insertIndex, track.toMediaItem())
    }

    private fun restartPositionTicker(isPlaying: Boolean) {
        positionTickerJob?.cancel()
        positionTickerJob = if (isPlaying) {
            scope.launch {
                while (isActive) {
                    delay(POSITION_UPDATE_INTERVAL_MS)
                    val mediaController = controller ?: continue
                    _state.update {
                        it.copy(
                            currentPositionMs = mediaController.currentPosition,
                            durationMs = mediaController.duration,
                        )
                    }
                }
            }
        } else {
            null
        }
    }

    private companion object {
        const val TAG = "PlaybackController"
        const val POSITION_UPDATE_INTERVAL_MS = 500L
    }
}

/**
 * Clamps a requested queue start index into `tracks`' valid range, pulled
 * out as a pure function (rather than left inline in [PlaybackController.playQueue])
 * so this off-by-one-prone bit of arithmetic is unit-testable without a real
 * `MediaController` — same reasoning as [playerStateToUiState]. Assumes
 * [tracks] is non-empty; callers already guard that separately.
 */
internal fun clampQueueStartIndex(tracks: List<Track>, startIndex: Int): Int =
    startIndex.coerceIn(0, tracks.lastIndex)

/** Index to insert a "play next" track at: right after the current item, or 0 if nothing is playing. */
internal fun playNextInsertIndex(currentMediaItemIndex: Int, queueSize: Int): Int =
    if (currentMediaItemIndex == C.INDEX_UNSET || queueSize == 0) 0 else currentMediaItemIndex + 1

/** True iff [index] falls within the queue's valid range `[0, queueSize)`. */
internal fun isValidQueueIndex(index: Int, queueSize: Int): Boolean =
    index in 0 until queueSize

/** True iff both [from] and [to] are valid queue indices per [isValidQueueIndex] (same-index is a valid no-op move). */
internal fun isValidMoveIndices(from: Int, to: Int, queueSize: Int): Boolean =
    isValidQueueIndex(from, queueSize) && isValidQueueIndex(to, queueSize)
