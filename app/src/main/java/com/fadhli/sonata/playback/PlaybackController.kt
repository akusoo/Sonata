package com.fadhli.sonata.playback

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.fadhli.sonata.data.listen.ListenSource
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.LastPlayedState
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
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
import kotlin.random.Random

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
 *  - every transport method (`play`, `seekTo`, ...) no-oping safely — not
 *    throwing — if called before [controller] is set. Because [isConnected]
 *    is visible in [state], the transport controls (play/pause, previous,
 *    next, shuffle, repeat) are disabled until it is true, so they never hit
 *    the no-op path; a replayed play/pause could also flip the user's intent.
 *  - queue requests (`playQueue`, `playQueueShuffled`, `playNext`,
 *    `addToQueue`) made during the connect window being kept in [PendingActions]
 *    and replayed in tap order once bound. Playing a list replaces the pending
 *    ones; play next / add to queue append, so every tap runs.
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
 * real-device verification. Same story for [restoreLastPlayedState]
 * (cold-start queue restore) — its index-remapping/filtering logic lives in
 * [reconcileRestoredQueue], which is tested; the method itself, and whether
 * [persistPlaybackState]'s event-driven writes land at the right moments in
 * practice, need a real device.
 *
 * Manual constructor injection, no DI framework, per `docs/CONVENTIONS.md`.
 */
class PlaybackController(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    // Smart shuffle's history snapshot (i67-a), read at every pick. A lambda over the process-wide
    // SmartShuffleSignalsSource's StateFlow `.value`, so constructing the controller never touches the database;
    // the default (no signals) makes every pick degrade to a plain random one, as tests and previews expect.
    private val smartShuffleSignals: () -> SmartShuffleSignals = { SmartShuffleSignals() },
    // Smart shuffle's "how similar" level (i67-b), read at every pick so a change applies from the next top-up. A
    // lambda over the application's eagerly collected preference, so the controller never waits on DataStore.
    private val smartShuffleSimilarity: () -> SmartShuffleSimilarity = { SmartShuffleSimilarity.BALANCED },
    // Media3's MediaController must be built and driven from a single
    // Looper-bound thread — the main thread in production. Overridable so
    // a future test could supply a test dispatcher; today's tests don't
    // exercise anything scheduled on this scope (see the class kdoc), so
    // this default is exercised by production code only.
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

    /**
     * Called with the tapped track whenever [playQueue] is invoked with `countAsUserPick = true` (a
     * row or tile the user tapped). Set once by the application to record play counts; null in tests.
     */
    var onUserPick: ((Track) -> Unit)? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null

    // Queue requests that arrived before the MediaController connected (taps right after a cold launch): kept in
    // tap order and replayed the moment the controller is up rather than silently dropped. Playing a list replaces
    // the pending ones (it replaces the queue anyway); play next / add to queue append.
    private val pendingPlayback = PendingActions()

    private val _state = MutableStateFlow(PlaybackUiState.DISCONNECTED)

    /** Current playback state. See the class kdoc for the connection-lifecycle contract. */
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    // Tracks already played, most recent first. Pushed from onMediaItemTransition and merged into every
    // state the controller publishes (playerStateToUiState knows nothing about it). In memory only.
    private var history: List<QueueItem> = emptyList()
    private var lastTransitionTrack: QueueItem? = null

    // Smart shuffle (3c-8): while true, every track change tops Up Next back up to SMART_SHUFFLE_TARGET random
    // library tracks. NOT the Media3 shuffle flag: the picks are already random, and Media3 inserts into a
    // shuffled queue at random play-order slots (some before the current track), so appending with Media3
    // shuffle ON would not reliably land "after the current one". The flag is folded into the published
    // shuffleModeEnabled so the Now Playing icon still shows shuffle as on. The flag is persisted with the last-played
    // state and restored on cold start; the library snapshot itself is not (it is re-read on restore).
    private var smartShuffleActive = false
    private var smartShuffleLibrary: List<Track> = emptyList()

    // i67-b: epoch millis smart shuffle's current session began (turned on, or restored on cold start), null while it is
    // off. In memory only: the session penalty for skipped suggestions applies to plays at or after this time, and a
    // process restart starts a new session, same as the smartShuffleActive lifetime it follows.
    private var smartShuffleSessionStartedAt: Long? = null

    /** Starts a smart-shuffle session over [libraryTracks] (turning on, or restoring on cold start). */
    private fun startSmartShuffle(libraryTracks: List<Track>) {
        smartShuffleLibrary = libraryTracks
        smartShuffleActive = true
        smartShuffleSessionStartedAt = System.currentTimeMillis()
    }

    /** Ends smart shuffle (no more top-ups) and drops the library snapshot and the session; tracks already queued stay. */
    private fun stopSmartShuffle() {
        smartShuffleActive = false
        smartShuffleLibrary = emptyList()
        smartShuffleSessionStartedAt = null
    }

    private val playerListener = object : Player.Listener {
        // Fires before onEvents refreshes _state, so _state.value.currentTrack is still the outgoing track.
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val incoming = mediaItem?.let { QueueItem.from(it) }
            history = pushHistory(
                history = history,
                // Two transitions in one flush would both see the same stale _state, so the last transition's
                // own incoming track wins; _state covers the first transition after connecting.
                outgoing = lastTransitionTrack ?: _state.value.currentTrack,
                incoming = incoming,
                reason = reason,
            )
            lastTransitionTrack = incoming
            topUpSmartShuffle()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            // Someone else (e.g. an external session controller) switched Media3 shuffle on: smart shuffle's appends
            // would scatter through the shuffle order, so it stands down.
            if (events.contains(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED) && player.shuffleModeEnabled) {
                stopSmartShuffle()
            }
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
                _state.value = publishedState(player)
                persistPlaybackState(player)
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
                _state.value = publishedState(connected)
                restartPositionTicker(connected.isPlaying)
                // A tap that came in before now plays; the cold-start restore then sees a non-empty queue and
                // leaves it alone.
                pendingPlayback.runAndClear()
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
        pendingPlayback.clear()
        history = emptyList()
        lastTransitionTrack = null
        stopSmartShuffle()
        _state.value = PlaybackUiState.DISCONNECTED
    }

    /**
     * Builds a queue from [tracks] (via [Track.toMediaItem]) and starts
     * playback at [startIndex]. This — not each screen keeping its own
     * ordering — is how a playlist/library screen hands off "what plays
     * next" to the controller, per `docs/ARCHITECTURE.md`'s queue design.
     * No-ops if [tracks] is empty. Before the controller has connected the request is kept (the latest one) and
     * replayed on connect.
     *
     * [countAsUserPick] is true only for a row/tile the user tapped: the tapped track is then reported to
     * [onUserPick] (play counts). Everything else (auto-advance, restore, play all, shuffle, overflow actions)
     * leaves it false and is never counted.
     */
    fun playQueue(tracks: List<Track>, startIndex: Int = 0, countAsUserPick: Boolean = false) {
        if (tracks.isEmpty()) return
        // Counted here, at the request, and not on the replay below or in onMediaItemTransition: a
        // tap before the controller connects is still one tap, and auto-advance is never a pick.
        if (countAsUserPick) onUserPick?.invoke(tracks[clampQueueStartIndex(tracks, startIndex)])
        startQueue(tracks, startIndex, tagStartAsUser = countAsUserPick)
    }

    /** [playQueue]'s body; [tagStartAsUser] tags the tapped item for listening history (also when replayed on connect). */
    private fun startQueue(tracks: List<Track>, startIndex: Int, tagStartAsUser: Boolean) {
        val mediaController = controller ?: run {
            pendingPlayback.replaceAll { startQueue(tracks, startIndex, tagStartAsUser) }
            return
        }
        stopSmartShuffle()
        val clampedIndex = clampQueueStartIndex(tracks, startIndex)
        val items = tracks.mapIndexed { index, track ->
            track.toMediaItem(if (tagStartAsUser && index == clampedIndex) ListenSource.USER else null)
        }
        mediaController.setMediaItems(items, clampedIndex, C.TIME_UNSET)
        mediaController.prepare()
        mediaController.play()
    }

    /**
     * Builds a queue from [tracks], turns shuffle ON and starts at the FIRST
     * item of the shuffle order, so the whole queue plays through in a random
     * order. (`playQueue` with an explicit start index cannot do this: with
     * shuffle on, playback continues along the shuffled order from that item's
     * slot, so the slots before it are never reached unless repeat-all is on.)
     * No-ops if [tracks] is empty. Before the controller has connected the request is kept (the latest one) and
     * replayed on connect.
     */
    fun playQueueShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val mediaController = controller ?: run {
            pendingPlayback.replaceAll { playQueueShuffled(tracks) }
            return
        }
        stopSmartShuffle()
        mediaController.shuffleModeEnabled = true
        // resetPosition = true starts at the default position of the first window IN SHUFFLE ORDER
        // (Media3 picks it with the shuffle mode already applied), unlike a fixed start index.
        mediaController.setMediaItems(tracks.map { it.toMediaItem() }, /* resetPosition = */ true)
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
        val mediaController = controller ?: return
        // An explicit set takes over from smart shuffle (it has its own way of being on).
        stopSmartShuffle()
        mediaController.shuffleModeEnabled = enabled
        _state.update { it.copy(shuffleModeEnabled = mediaController.shuffleModeEnabled) }
        persistPlaybackState(mediaController)
    }

    /**
     * Toggles shuffle. Turning it OFF clears both the Media3 flag and smart shuffle (no more top-ups;
     * tracks already queued stay). Turning it ON with Up Next empty starts smart shuffle instead of
     * flipping the Media3 flag: it appends up to [SMART_SHUFFLE_TARGET] random tracks from
     * [libraryTracks] (never the current track or one already queued) and keeps topping up on every
     * track change; with an Up Next already in place it just flips the Media3 flag, as before.
     * [libraryTracks] is only read when turning on; pass the whole library.
     */
    fun toggleShuffle(libraryTracks: List<Track> = emptyList()) {
        val mediaController = controller ?: return
        if (mediaController.shuffleModeEnabled || smartShuffleActive) {
            mediaController.shuffleModeEnabled = false
            stopSmartShuffle()
            _state.update { it.copy(shuffleModeEnabled = false) }
            persistPlaybackState(mediaController)
            return
        }
        if (isUpNextEmpty(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)) {
            startSmartShuffle(libraryTracks)
            topUpSmartShuffle()
            _state.update { it.copy(shuffleModeEnabled = true) }
            persistPlaybackState(mediaController)
        } else {
            mediaController.shuffleModeEnabled = true
        }
    }

    /**
     * While smart shuffle is active, appends random library tracks so Up Next is back at
     * [SMART_SHUFFLE_TARGET]. Reads the queue straight from the controller (not [_state], which lags one
     * event behind), excludes every queued id, and appends at the end via [addToQueueInsertIndex].
     */
    private fun topUpSmartShuffle() {
        if (!smartShuffleActive) return
        val mediaController = controller ?: return
        val order = windowIndicesInPlayOrder(mediaController)
        val position = order.indexOf(mediaController.currentMediaItemIndex)
        if (position < 0) return
        val needed = smartShuffleTopUpCount(upNextCount = order.size - 1 - position)
        if (needed == 0) return
        val queuedIds = (0 until mediaController.mediaItemCount)
            .mapNotNullTo(HashSet()) { mediaController.getMediaItemAt(it).mediaId.toLongOrNull() }
        // The reference tracks come from the library snapshot by id, not from queue items: the picker needs genre,
        // year and artists, which a MediaItem does not carry. A track missing from the snapshot (deleted since)
        // resolves to null and the picker degrades for that pick. Shuffle is off while smart shuffle runs, so the
        // last item in play order is the one the first pick will directly follow.
        val libraryById = smartShuffleLibrary.associateBy { it.id }
        val playing = mediaController.currentMediaItem?.mediaId?.toLongOrNull()?.let(libraryById::get)
        val lastQueued = order.lastOrNull()
            ?.let { mediaController.getMediaItemAt(it).mediaId.toLongOrNull() }
            ?.let(libraryById::get)
        val picks = pickSmartShuffleTracks(
            library = smartShuffleLibrary,
            signals = smartShuffleSignals(),
            alreadyQueued = queuedIds,
            playing = playing,
            lastQueued = lastQueued,
            count = needed,
            now = System.currentTimeMillis(),
            random = Random.Default,
            sessionStartedAt = smartShuffleSessionStartedAt,
            similarity = smartShuffleSimilarity(),
        )
        if (picks.isEmpty()) return
        mediaController.addMediaItems(
            addToQueueInsertIndex(mediaController.currentMediaItemIndex, mediaController.mediaItemCount),
            picks.map { it.toMediaItem(ListenSource.SMART_SHUFFLE) },
        )
    }

    /** [playerStateToUiState] plus what the controller keeps itself: the history and smart shuffle's "on". */
    private fun publishedState(player: Player): PlaybackUiState =
        playerStateToUiState(player, isConnected = true).copy(
            history = history,
            shuffleModeEnabled = player.shuffleModeEnabled || smartShuffleActive,
        )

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
     * into). Before the controller has connected the request is kept and replayed, in tap order, on connect.
     */
    fun playNext(track: Track) {
        val mediaController = controller ?: run {
            pendingPlayback.append { playNext(track) }
            return
        }
        if (mediaController.mediaItemCount == 0) {
            playQueue(listOf(track))
            return
        }
        val insertIndex = playNextInsertIndex(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)
        mediaController.addMediaItem(insertIndex, track.toMediaItem())
    }

    /**
     * Replays a [track] picked from the Queue screen's HISTORY: inserts it right after the current item and
     * jumps to it, so Up Next is untouched and plays on after it. Counts as a user pick ([onUserPick]) once,
     * here. Smart shuffle stays on (Up Next is not replaced). With nothing loaded it starts a fresh queue of
     * just [track]. No-op before the controller has connected, like [playNext].
     */
    fun replayTrack(track: Track) {
        val mediaController = controller ?: return
        if (mediaController.mediaItemCount == 0) {
            playQueue(listOf(track), countAsUserPick = true)
            return
        }
        onUserPick?.invoke(track)
        val insertIndex = playNextInsertIndex(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)
        mediaController.addMediaItem(insertIndex, track.toMediaItem(ListenSource.USER))
        mediaController.seekTo(insertIndex, 0L)
        mediaController.play()
    }

    /**
     * Appends [track] to the end of the queue. If nothing is loaded yet,
     * starts a fresh queue with just [track] instead. Before the controller has
     * connected the request is kept and replayed, in tap order, on connect.
     *
     * With shuffle on this is the end of the queue, not of the play order:
     * Media3's default shuffle order (1.5.1, `DefaultShuffleOrder.cloneAndInsert`)
     * puts an inserted item at a random play-order position, the same as
     * [playNext].
     */
    fun addToQueue(track: Track) {
        val mediaController = controller ?: run {
            pendingPlayback.append { addToQueue(track) }
            return
        }
        if (mediaController.mediaItemCount == 0) {
            playQueue(listOf(track))
            return
        }
        val insertIndex = addToQueueInsertIndex(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)
        mediaController.addMediaItem(insertIndex, track.toMediaItem())
    }

    /**
     * Removes every queue item except the current one; the current track keeps
     * playing and keeps its position. If nothing is loaded or there is no
     * current item, no-ops.
     *
     * Ranges are in physical window indices ([clearQueueRanges]), so shuffle
     * order is irrelevant. Removing only non-current windows does not touch the
     * playing period: Media3 re-resolves the current window against the new
     * timeline, so playback and position carry through (no discontinuity, no
     * re-prepare). The tail goes first so the head range's indices (computed
     * up front) are not shifted by the first removal.
     */
    fun clearQueue() {
        val mediaController = controller ?: return
        stopSmartShuffle()
        val ranges = clearQueueRanges(mediaController.currentMediaItemIndex, mediaController.mediaItemCount)
        for (range in ranges) {
            mediaController.removeMediaItems(range.first, range.last + 1)
        }
        persistPlaybackState(mediaController)
    }

    /**
     * Forces an immediate persistence write of the current playback state —
     * call this from an `ON_STOP` lifecycle hook as a safety net alongside
     * the event-driven writes in [playerListener]. A UI-layer
     * `LifecycleEventObserver` calling this on `ON_STOP` is a separate
     * integration step in `MainActivity.kt`, not this class's concern.
     */
    fun persistStateNow() {
        val mediaController = controller ?: return
        persistPlaybackState(mediaController)
    }

    /**
     * Restores the last-played queue (if any) into a PAUSED state at its
     * saved position -- deliberately does not call `play()`. No-ops if: the
     * controller isn't connected; something is already loaded
     * (`mediaItemCount > 0` -- don't clobber a session that survived an
     * Activity recreation/config change without process death); nothing was
     * ever saved; or none of the saved track IDs still exist in
     * [availableTracks] (deleted from the device since last session).
     *
     * Not unit-testable headlessly -- needs a real [MediaController], same
     * documented limitation as [connect]/[playQueue]/every other method
     * touching [controller] directly (see the class kdoc's
     * "Untestable-headlessly parts" section). The pure logic it depends on,
     * [reconcileRestoredQueue], is what's actually tested.
     */
    suspend fun restoreLastPlayedState(availableTracks: List<Track>, libraryTracks: List<Track>) {
        val mediaController = controller ?: return
        if (mediaController.mediaItemCount > 0) return
        val saved = preferencesRepository.readLastPlayedState() ?: return
        // The read above suspends, and the user can tap a track in that gap. Check again now, with nothing
        // suspending between this check and setMediaItems below, so a restore never overwrites playback the user
        // just started with the old queue (paused).
        if (mediaController.mediaItemCount > 0) return
        val result = reconcileRestoredQueue(saved.queueTrackIds, saved.currentIndex, availableTracks) ?: return
        // Set shuffle/repeat BEFORE setMediaItems so Media3 computes its
        // shuffle order against the final flag state in one pass, rather
        // than reshuffling right after load.
        // Media3 flag and smart shuffle are never both on; the Media3 flag wins, same as in onEvents.
        val restoreSmartShuffle = shouldRestoreSmartShuffle(saved.smartShuffleEnabled, saved.shuffleEnabled)
        mediaController.shuffleModeEnabled = saved.shuffleEnabled
        mediaController.repeatMode = saved.repeatMode.toPlayerRepeatMode()
        mediaController.setMediaItems(result.tracks.map { it.toMediaItem() }, result.currentIndex, saved.positionMs)
        mediaController.prepare()
        if (restoreSmartShuffle) {
            startSmartShuffle(libraryTracks)
            topUpSmartShuffle()
            _state.update { it.copy(shuffleModeEnabled = true) }
        }
        // Deliberately no play() -- restore paused, not auto-playing.
    }

    /**
     * Persists playback state at real state-change moments (play/pause,
     * skip, seek-settle, queue mutation -- the same [Player.Events] filter
     * [playerListener] already applies), not the 500ms position ticker.
     * `queueTrackIds`/`currentIndex` here are in Media3's raw
     * insertion/physical-order index space (same as [playNext]'s walk),
     * deliberately not the play-order/shuffle-translated space
     * [windowIndicesInPlayOrder] produces for the queue-mutation methods --
     * on restore the queue is rebuilt via `setMediaItems` in this same saved
     * insertion order, with `shuffleEnabled` reapplied as a flag afterward,
     * so there's no need to persist a specific shuffle ordering.
     */
    private fun persistPlaybackState(player: Player) {
        scope.launch {
            val mediaIds = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
            val trackIds = mediaIds.map { it.toLongOrNull() }
            if (trackIds.any { it == null }) return@launch // malformed mediaId -- don't persist a misaligned queue/index pair
            preferencesRepository.saveLastPlayedState(
                LastPlayedState(
                    queueTrackIds = trackIds.filterNotNull(),
                    currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
                    positionMs = player.currentPosition,
                    shuffleEnabled = player.shuffleModeEnabled,
                    repeatMode = RepeatMode.fromPlayerRepeatMode(player.repeatMode),
                    smartShuffleEnabled = smartShuffleActive,
                ),
            )
        }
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

/** Index to append a track to the queue at: always the end (mediaItemCount), or 0 if nothing is loaded. */
internal fun addToQueueInsertIndex(currentMediaItemIndex: Int, queueSize: Int): Int =
    queueSize

/** Smart shuffle comes back on restore only if it was on and the Media3 flag was not (the flag wins, as in onEvents). */
internal fun shouldRestoreSmartShuffle(smartShuffleEnabled: Boolean, media3ShuffleEnabled: Boolean): Boolean =
    smartShuffleEnabled && !media3ShuffleEnabled

/**
 * Computes the physical index ranges to remove when clearing the queue:
 * removes everything after the current index first, then everything before,
 * so the current index doesn't shift during removal. Returns empty list if
 * the current index is invalid or there's nothing to remove.
 */
internal fun clearQueueRanges(currentIndex: Int, itemCount: Int): List<IntRange> {
    // Invalid current index or empty queue — nothing to remove
    if (currentIndex < 0 || currentIndex >= itemCount || itemCount == 0) return emptyList()

    val ranges = mutableListOf<IntRange>()

    // Remove everything after current index first
    if (currentIndex + 1 < itemCount) {
        ranges.add(IntRange(currentIndex + 1, itemCount - 1))
    }

    // Then remove everything before current index
    if (currentIndex > 0) {
        ranges.add(IntRange(0, currentIndex - 1))
    }

    return ranges
}

/** True iff [index] falls within the queue's valid range `[0, queueSize)`. */
internal fun isValidQueueIndex(index: Int, queueSize: Int): Boolean =
    index in 0 until queueSize

/** True iff both [from] and [to] are valid queue indices per [isValidQueueIndex] (same-index is a valid no-op move). */
internal fun isValidMoveIndices(from: Int, to: Int, queueSize: Int): Boolean =
    isValidQueueIndex(from, queueSize) && isValidQueueIndex(to, queueSize)

/** The result of reconciling a saved queue against the device's current library — see [reconcileRestoredQueue]. */
data class RestoreResult(val tracks: List<Track>, val currentIndex: Int)

/**
 * Reconciles a saved queue ([savedTrackIds]/[savedIndex], as persisted by
 * `PreferencesRepository.saveLastPlayedState`) against the tracks that still
 * exist on the device ([availableTracks]) for cold-start restore. Pulled out
 * as a pure function (same reasoning as [clampQueueStartIndex]) so this
 * logic — order preservation, index remapping by track identity, deleted-
 * track filtering — is unit-testable without a real `MediaController`; see
 * [PlaybackController.restoreLastPlayedState].
 *
 * - Tracks are restored in *saved* order, not [availableTracks] order, and
 *   any saved ID no longer present in [availableTracks] (deleted from the
 *   device since last session) is dropped, preserving the relative order of
 *   survivors. Duplicate saved IDs (the same track queued twice) each get
 *   their own entry.
 * - [savedIndex] is remapped by *original-position identity*, not raw index
 *   arithmetic: it tracks which position in [savedTrackIds] survives to
 *   which new position, so a saved queue with the same track ID repeated
 *   (see the duplicate-track tests) still resolves the *specific* occurrence
 *   that was playing, not just "the first match for that ID".
 * - Falls back to index 0 when [savedIndex] itself is out of bounds for
 *   [savedTrackIds], or when the track at that saved position didn't survive
 *   filtering (deleted since last session).
 * - Returns null when [savedTrackIds] is empty, or when none of its tracks
 *   survive filtering (nothing left to restore).
 */
internal fun reconcileRestoredQueue(
    savedTrackIds: List<Long>,
    savedIndex: Int,
    availableTracks: List<Track>,
): RestoreResult? {
    if (savedTrackIds.isEmpty()) return null

    val availableById = availableTracks.associateBy { it.id }
    val survivingOriginalIndices = mutableListOf<Int>()
    val tracks = mutableListOf<Track>()
    savedTrackIds.forEachIndexed { originalIndex, trackId ->
        val track = availableById[trackId]
        if (track != null) {
            survivingOriginalIndices += originalIndex
            tracks += track
        }
    }
    if (tracks.isEmpty()) return null

    val currentIndex = if (savedIndex in savedTrackIds.indices) {
        survivingOriginalIndices.indexOf(savedIndex).takeIf { it != -1 } ?: 0
    } else {
        0
    }

    return RestoreResult(tracks = tracks, currentIndex = currentIndex)
}
