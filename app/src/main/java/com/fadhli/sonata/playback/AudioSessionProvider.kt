package com.fadhli.sonata.playback

/**
 * CONTRACT STUB (i16, tests-first). Only the shape is established so the tests compile; the
 * implementing subagent owns the real behaviour and may change the signature as long as the
 * tests in `AudioSessionProviderTest` still hold.
 *
 * Process-scoped holder for the single audio session id Sonata's ExoPlayer uses, so the UI can
 * open the system equalizer for the same session the service plays into.
 *
 * [generateSessionId] is the source of a fresh id (production: `AudioManager.generateAudioSessionId()`).
 */
class AudioSessionProvider(generateSessionId: () -> Int) {

    /** Returns the process-wide id; generated on first call, the same id on every call after. */
    fun audioSessionId(): Int = TODO("i16: AudioSessionProvider.audioSessionId not implemented")
}
