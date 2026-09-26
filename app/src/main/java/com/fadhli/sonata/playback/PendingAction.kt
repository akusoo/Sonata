package com.fadhli.sonata.playback

/**
 * Holds ONE action that arrived before the [PlaybackController]'s MediaController had connected, so the first tap
 * after a cold launch is replayed on connect instead of silently dropped. The latest offer wins (a second tap
 * replaces the first: the user's most recent intent is what should play), and an action runs at most once.
 */
internal class PendingAction {
    /** Remembers [action], replacing any earlier one. */
    fun offer(action: () -> Unit): Unit = TODO("3c-11: not implemented yet")

    /** Runs the remembered action, if any, and forgets it. Returns whether one ran. */
    fun runAndClear(): Boolean = TODO("3c-11: not implemented yet")

    /** Forgets the remembered action without running it. */
    fun clear(): Unit = TODO("3c-11: not implemented yet")
}
