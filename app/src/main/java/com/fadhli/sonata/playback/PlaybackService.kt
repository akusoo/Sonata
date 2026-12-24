package com.fadhli.sonata.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import android.util.Log
import android.content.Context
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.fadhli.sonata.MainActivity
import com.fadhli.sonata.R
import com.fadhli.sonata.SonataApplication
import com.fadhli.sonata.data.listen.ListenRules
import com.fadhli.sonata.data.listen.ListenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns the app's single [ExoPlayer] instance and the [MediaSession] wrapping
 * it. This is the only place in the app that touches `ExoPlayer` directly —
 * everything else (UI, `PlaybackController`) talks to it through a
 * [androidx.media3.session.MediaController] bound to this service's session,
 * per `docs/ARCHITECTURE.md`.
 *
 * Extending [MediaSessionService] rather than a plain `Service` is what
 * makes background playback, the system media notification, and lockscreen/
 * Bluetooth/Android Auto controls work without hand-written
 * `NotificationCompat.MediaStyle` code: as long as a [MediaSession] exists,
 * Media3's [DefaultMediaNotificationProvider] (configured in `onCreate` with
 * Sonata's own small icon, `R.drawable.ic_stat_sonata`) builds and posts the
 * notification (and starts/stops foreground state)
 * automatically as playback starts and stops, gating its own display against
 * `POST_NOTIFICATIONS` (API 33+) internally — no runtime permission check
 * needed here.
 *
 * Audio focus is handled by ExoPlayer itself ([AudioAttributes] +
 * `handleAudioFocus = true` below), not a hand-rolled
 * `AudioManager.OnAudioFocusChangeListener` — Media3's built-in focus
 * manager already does the right thing for the transient-loss-duck /
 * permanent-loss-pause / regain-resume cases this app needs.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var audioSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    // Listening history (i52): the tracker lives here, next to the player, so it keeps counting with the UI closed.
    private var listenTracker: ListenTracker? = null
    private var listenRecorder: ListenRecorder? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listenTick = object : Runnable {
        override fun run() {
            val exo = player ?: return
            reportDuration(exo)
            listenTracker?.onTick()
            scheduleListenTick(exo)
        }
    }

    private val listenListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val exo = player ?: return
            val tag = mediaItem?.mediaMetadata?.extras?.getString(EXTRA_LISTEN_SOURCE)
                ?.let { ListenSource.fromStored(it) }
            val autoOrRepeat = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            listenTracker?.onItemBecameCurrent(
                trackId = mediaItem?.mediaId?.toLongOrNull(),
                durationMs = knownDurationMs(exo, mediaItem),
                source = resolveListenSource(tag, autoOrRepeat),
            )
            mainHandler.removeCallbacks(listenTick)
            if (exo.isPlaying) scheduleListenTick(exo)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val exo = player ?: return
            mainHandler.removeCallbacks(listenTick)
            reportDuration(exo)
            listenTracker?.onIsPlayingChanged(isPlaying)
            if (isPlaying) scheduleListenTick(exo)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) player?.let { reportDuration(it) }
        }
    }

    // ReplayGain (i49-a): the processor sits in the audio sink; factor is set from the main thread.
    // At an automatic track change the new factor can land a fraction of a second after the new song
    // starts (the sink still holds a little of the old one); accepted for this slice.
    private val replayGainProcessor = ReplayGainAudioProcessor()
    private var replayGainMode: ReplayGainMode = ReplayGainMode.TRACK
    private var replayGainInfo: ReplayGainInfo? = null
    private var serviceScope: CoroutineScope? = null

    private val replayGainListener = object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            replayGainInfo = try {
                val metadata = tracks.groups
                    .filter { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                    .flatMap { group ->
                        (0 until group.length).filter { group.isTrackSelected(it) }
                            .mapNotNull { group.getTrackFormat(it).metadata }
                    }
                replayGainInfoFrom(metadata)
            } catch (e: Exception) {
                Log.w(TAG, "ReplayGain tag read failed; playing at unity", e)
                null
            }
            applyReplayGain()
        }
    }

    private fun applyReplayGain() {
        replayGainProcessor.factor = try {
            replayGainInfo?.let { replayGainFactor(it, replayGainMode) } ?: 1.0f
        } catch (e: Exception) {
            Log.w(TAG, "ReplayGain factor failed; playing at unity", e)
            1.0f
        }
    }

    private fun reportDuration(exo: ExoPlayer) {
        knownDurationMs(exo, exo.currentMediaItem)?.let { listenTracker?.onDurationKnown(it) }
    }

    /**
     * The player's duration once it knows it, else the library duration the item was built with: right
     * after a gapless auto-advance the player can still report unset, and without a duration a short
     * track would be judged against the 30 s cap and read as skipped.
     */
    private fun knownDurationMs(exo: ExoPlayer, mediaItem: MediaItem?): Long? =
        exo.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: mediaItem?.mediaMetadata?.extras?.getLong(EXTRA_DURATION_MS)?.takeIf { it > 0L }

    /**
     * One delayed callback on the main looper: the regular 30 s flush, or earlier if the listened
     * threshold falls before that so the crossing is recorded when it happens.
     */
    private fun scheduleListenTick(exo: ExoPlayer) {
        val tracker = listenTracker ?: return
        val duration = knownDurationMs(exo, exo.currentMediaItem)
        val threshold = if (duration == null) ListenRules.LISTENED_CAP_MS else minOf(ListenRules.LISTENED_CAP_MS, duration / 2)
        val untilThreshold = threshold - tracker.currentListenedMs()
        val delay = if (untilThreshold > 0L) minOf(LISTEN_TICK_MS, untilThreshold) else LISTEN_TICK_MS
        mainHandler.removeCallbacks(listenTick)
        mainHandler.postDelayed(listenTick, delay)
    }

    // Headset auto-play (i51-a): the callback only feeds the tracker; the decision is shouldAutoPlay.
    // Works while this process is alive, by design (no manifest receiver, no extra permission).
    private var audioManager: AudioManager? = null
    private var headsetTracker: HeadsetConnectionTracker? = null

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = onOutputDevicesChanged(emptySet())

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) =
            onOutputDevicesChanged(removedDevices.mapTo(HashSet()) { it.id })
    }

    /** Connected output sinks by type; [excludedIds] covers a platform that still lists a device being removed. */
    private fun outputDeviceTypes(excludedIds: Set<Int> = emptySet()): List<Int> =
        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.filter { it.isSink && it.id !in excludedIds }
            ?.map { it.type }
            ?: emptyList()

    private fun onOutputDevicesChanged(removedIds: Set<Int>) {
        val tracker = headsetTracker ?: return
        if (!tracker.update(outputDeviceTypes(removedIds))) return
        // A real none -> headset transition, once per connection (the tracker swallows A2DP + BLE repeats).
        val scope = serviceScope ?: return
        val app = application as SonataApplication
        scope.launch {
            val enabled = try {
                app.preferencesRepository.autoPlayOnHeadset.first()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto-play preference read failed; not auto-playing", e)
                return@launch
            }
            // Player state is read after the preference answered, so it is current at decision time.
            val exo = player ?: return@launch
            if (!tracker.isConnected) return@launch // unplugged again while the read was in flight
            val sonataPlaying = exo.isPlaying
            // isMusicActive is true for Sonata's own audio too; shouldAutoPlay already refuses when
            // Sonata is playing, so only count it as another app when Sonata is not the one playing.
            val otherAppPlaying = !sonataPlaying && audioManager?.isMusicActive == true
            if (shouldAutoPlay(enabled, headsetWasConnected = false, headsetIsConnected = true, exo.mediaItemCount, sonataPlaying, otherAppPlaying)) {
                if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
                exo.play()
            }
        }
    }

    // Android 12+ can refuse to start the foreground service when playback begins from the background
    // (auto-play with no activity). Pause again so sound never plays without a notification.
    private val serviceListener = object : Listener {
        override fun onForegroundServiceStartNotAllowedException() {
            Log.w(TAG, "Foreground service start not allowed; pausing playback")
            player?.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        setListener(serviceListener)
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_stat_sonata)
            },
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, ReplayGainRenderersFactory(this, replayGainProcessor))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            // Local audio playback only (no network I/O), so a CPU wake lock is
            // what's needed to keep decoding/output alive with the screen off —
            // not the network wake lock WAKE_MODE_NETWORK implies.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player = exoPlayer

        val app = application as SonataApplication
        val recorder = ListenRecorder(app.listenRepository, app.applicationScope, Dispatchers.IO.limitedParallelism(1))
        listenRecorder = recorder
        listenTracker = ListenTracker(
            elapsedRealtimeMs = SystemClock::elapsedRealtime,
            wallClockMs = System::currentTimeMillis,
            sink = recorder,
        )
        exoPlayer.addListener(listenListener)
        exoPlayer.addListener(replayGainListener)

        // Saved ReplayGain mode: collected for the service's lifetime, never awaited here. TRACK until
        // the first read answers.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        scope.launch {
            try {
                app.preferencesRepository.replayGainMode.collect { mode ->
                    replayGainMode = mode
                    applyReplayGain()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "ReplayGain mode read failed; keeping $replayGainMode", e)
            }
        }

        val am = getSystemService(AudioManager::class.java)
        audioManager = am
        if (am != null) {
            // Seeded with the devices already connected so opening the app with earphones in is never a
            // connection; the callback's own initial call then repeats this state.
            val tracker = HeadsetConnectionTracker(Build.VERSION.SDK_INT)
            headsetTracker = tracker
            tracker.update(outputDeviceTypes())
            am.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        }

        // One stable session id per process so the UI can open the system equalizer for it, and
        // OEM effects attach even while the panel is closed (i16).
        audioSessionId = app.audioSessionProvider.audioSessionId()
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            exoPlayer.setAudioSessionId(audioSessionId)
            sendAudioEffectSessionBroadcast(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
        }

        // Tapping the notification/lockscreen art re-opens the app instead of
        // leaving the user stranded on whatever launched playback.
        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /**
     * Called when the user swipes the app away from recents. See
     * [shouldStopOnTaskRemoved] for the actual stop/keep-alive decision.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (shouldStopOnTaskRemoved(mediaSession?.player)) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun sendAudioEffectSessionBroadcast(action: String) {
        sendBroadcast(
            Intent(action)
                .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC),
        )
    }

    override fun onDestroy() {
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            sendAudioEffectSessionBroadcast(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        // Released independently, not gated on the other being non-null: if
        // onCreate ever threw after `player` was assigned but before
        // `mediaSession` finished building, both still need releasing here
        // rather than leaking the player.
        mainHandler.removeCallbacks(listenTick)
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        audioManager = null
        headsetTracker = null
        clearListener()
        serviceScope?.cancel()
        serviceScope = null
        player?.removeListener(listenListener)
        player?.removeListener(replayGainListener)
        // Flush the current play before the player goes; the write lands on the application scope.
        listenTracker?.onRelease()
        listenTracker = null
        listenRecorder?.close()
        listenRecorder = null
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private companion object {
        const val LISTEN_TICK_MS = 30_000L
        const val TAG = "PlaybackService"
    }
}

/**
 * Default renderers with the [ReplayGainAudioProcessor] added to the audio sink. Nothing else about
 * the output path changes (no offload, no float output).
 */
@OptIn(UnstableApi::class)
private class ReplayGainRenderersFactory(
    context: Context,
    private val processor: ReplayGainAudioProcessor,
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .setAudioProcessors(arrayOf(processor))
        .build()
}
