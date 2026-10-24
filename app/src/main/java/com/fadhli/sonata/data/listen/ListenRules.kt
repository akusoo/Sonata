package com.fadhli.sonata.data.listen

/**
 * The one place that decides whether a recorded play counts as LISTENED (otherwise SKIPPED). The status is
 * derived from the raw numbers and never stored, so changing it needs no migration.
 *
 * `ListenDao` applies the same rule in SQL with [LISTENED_CAP_MS] passed in; `ListenDaoTest` pins that the
 * two agree.
 */
object ListenRules {

    /** A play is listened at this many ms at most (shorter tracks need only half of their duration). */
    const val LISTENED_CAP_MS = 30_000L

    /** LISTENED when `listenedMs >= min(cap, durationMs / 2)`; an unknown, zero or negative duration uses the cap. */
    fun isListened(listenedMs: Long, durationMs: Long?): Boolean {
        val threshold = if (durationMs == null || durationMs <= 0L) LISTENED_CAP_MS else minOf(LISTENED_CAP_MS, durationMs / 2)
        return listenedMs >= threshold
    }
}
