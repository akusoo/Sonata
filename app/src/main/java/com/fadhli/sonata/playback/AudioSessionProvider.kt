package com.fadhli.sonata.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/**
 * Process-scoped holder for the single audio session id Sonata's ExoPlayer uses, so the UI can
 * open the system equalizer for the same session the service plays into. The UI and the service
 * share a process, so both read the same instance (see `SonataApplication.audioSessionProvider`).
 *
 * [generateSessionId] is the source of a fresh id (production: `AudioManager.generateAudioSessionId()`).
 * A failed generation (zero or negative, e.g. `AudioManager.ERROR`) is never handed out or cached.
 */
@OptIn(UnstableApi::class)
class AudioSessionProvider(private val generateSessionId: () -> Int) {

    private var cached: Int = C.AUDIO_SESSION_ID_UNSET

    /**
     * Returns the process-wide id; generated on first call, the same id on every call after.
     * Retries a few times if the platform fails to generate one; if it still fails, returns
     * [C.AUDIO_SESSION_ID_UNSET] (ExoPlayer then picks its own session) without caching it.
     */
    @Synchronized
    fun audioSessionId(): Int {
        if (cached != C.AUDIO_SESSION_ID_UNSET) return cached
        repeat(MAX_ATTEMPTS) {
            val id = generateSessionId()
            if (id > 0) {
                cached = id
                return id
            }
        }
        return C.AUDIO_SESSION_ID_UNSET
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}
