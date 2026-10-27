package com.fadhli.sonata.data.smartshuffle

import com.fadhli.sonata.playback.LearnedTransitions

/**
 * How often a track was LISTENED to (i52's rule, `ListenRules`), and when it last started. [lastListenedAt] is
 * epoch millis of the newest listened play, null when the track was never listened to.
 */
data class ListenStat(val listenedCount: Int, val lastListenedAt: Long?)

/**
 * Everything smart shuffle's picker reads about the user's own history, per MediaStore track id (i67-a). A plain
 * value: no Android or Media3 types, so the picker stays a pure function. Built by [SmartShuffleSignalsSource].
 *
 * Tracks with no signal have no entry. An empty instance means "no signals": the picker then degrades to today's
 * plain random pick.
 */
data class SmartShuffleSignals(
    val ratings: Map<Long, Int> = emptyMap(),
    val favorites: Set<Long> = emptySet(),
    val listens: Map<Long, ListenStat> = emptyMap(),
    val tapCounts: Map<Long, Int> = emptyMap(),
    /** i67-b: which genres and artists Fadli plays one after another (see `learnTransitions`). */
    val learned: LearnedTransitions = LearnedTransitions.EMPTY,
    /** i67-b: smart-shuffle suggestions that were skipped (a SMART_SHUFFLE play whose status is SKIPPED), oldest first. */
    val skippedSuggestions: List<SkippedSuggestion> = emptyList(),
)

/**
 * One skipped smart-shuffle suggestion (i67-b): the track, and when its play started (epoch millis). Its age and the
 * session it belongs to are decided by the picker, which reads [SmartShuffleSignals] and the current time.
 */
data class SkippedSuggestion(val trackId: Long, val startedAt: Long)
