package com.fadhli.sonata.playback

/**
 * Actions that arrived before the [PlaybackController]'s MediaController had connected (taps in the first seconds
 * after a cold launch), kept in tap order and replayed on connect instead of silently dropped. Each action runs at
 * most once.
 *
 * Queue edits ("play next", "add to queue") are [append]ed, so every tap runs. Playing a list replaces the whole
 * queue, so it [replaceAll]s: whatever was pending before it would have been overwritten anyway, and the latest
 * "play a list" wins.
 */
internal class PendingActions {
    private var actions = mutableListOf<() -> Unit>()

    /** Adds [action] behind everything already pending. */
    fun append(action: () -> Unit) {
        actions += action
    }

    /** Drops everything pending and keeps only [action]. */
    fun replaceAll(action: () -> Unit) {
        actions = mutableListOf(action)
    }

    /** Runs everything pending in order and forgets it. Returns whether any action ran. */
    fun runAndClear(): Boolean {
        // Forget first, so an action that adds another (or re-enters) does not run twice or lose it: what it
        // adds waits for the next run.
        val pending = actions
        if (pending.isEmpty()) return false
        actions = mutableListOf()
        pending.forEach { it() }
        return true
    }

    /** Forgets everything pending without running it. */
    fun clear() {
        actions = mutableListOf()
    }
}
