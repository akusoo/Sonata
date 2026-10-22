package com.fadhli.sonata.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.media3.common.AudioAttributes
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.fadhli.sonata.MainActivity
import com.fadhli.sonata.SonataApplication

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
 * Media3's default [androidx.media3.session.MediaNotification.Provider]
 * builds and posts the notification (and starts/stops foreground state)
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

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            // Local audio playback only (no network I/O), so a CPU wake lock is
            // what's needed to keep decoding/output alive with the screen off —
            // not the network wake lock WAKE_MODE_NETWORK implies.
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player = exoPlayer

        // One stable session id per process so the UI can open the system equalizer for it, and
        // OEM effects attach even while the panel is closed (i16).
        audioSessionId = (application as SonataApplication).audioSessionProvider.audioSessionId()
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
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
