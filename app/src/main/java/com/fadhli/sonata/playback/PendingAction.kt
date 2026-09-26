package com.fadhli.sonata.playback

/**
 * Holds ONE action that arrived before the [PlaybackController]'s MediaController had connected, so the first tap
 * after a cold launch is replayed on connect instead of silently dropped. The latest offer wins (a second tap
 * replaces the first: the user's most recent intent is what should play), and an action runs at most once.
 */
internal class PendingAction {
    private var action: (() -> Unit)? = null

    /** Remembers [action], replacing any earlier one. */
    fun offer(action: () -> Unit) {
        this.action = action
    }

    /** Runs the remembered action, if any, and forgets it. Returns whether one ran. */
    fun runAndClear(): Boolean {
        // Forget first, so an action that offers another (or re-enters) does not run twice or lose its offer.
        val pending = action ?: return false
        action = null
        pending()
        return true
    }

    /** Forgets the remembered action without running it. */
    fun clear() {
        action = null
    }
}
