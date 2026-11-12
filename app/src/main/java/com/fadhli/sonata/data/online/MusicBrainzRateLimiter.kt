package com.fadhli.sonata.data.online

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Process-wide MusicBrainz limiter (at most one request per [minIntervalMs]). One instance is shared by every caller
 * (i117-a later too), so [acquire] serializes callers.
 *
 * [clock] is monotonic milliseconds; [sleep] waits. Both are injectable so tests drive time.
 */
class MusicBrainzRateLimiter(
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val minIntervalMs: Long = 1_000L,
) {
    private val mutex = Mutex()
    private var lastGrantedAt: Long? = null

    /** Returns when the caller may send its request: at once if the last one was [minIntervalMs] or more ago. */
    suspend fun acquire() {
        mutex.withLock {
            val last = lastGrantedAt
            if (last != null) {
                val wait = minIntervalMs - (clock() - last)
                if (wait > 0) sleep(wait)
            }
            lastGrantedAt = clock()
        }
    }
}
