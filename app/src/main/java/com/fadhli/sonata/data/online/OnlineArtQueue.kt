package com.fadhli.sonata.data.online

import java.util.ArrayDeque
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** An album to look up: its [key] (`onlineAlbumKey`, never null here) and what the matcher needs. */
data class OnlineQueueAlbum(val key: String, val local: LocalAlbumForMatch)

/** One library album for the low-priority sweep; [hasEmbeddedArt] probes the file's own art (small size, off main). */
class OnlineSweepAlbum(val album: OnlineQueueAlbum, val hasEmbeddedArt: suspend () -> Boolean)

/** What [OnlineSourcesCoordinator] drives; an interface so its test runs without a real queue. */
interface OnlineWorker {
    fun start()
    fun stop()
    fun wake()
}

/**
 * The background queue for Online sources (i116-a): one album in flight at a time, in this order:
 *  1. visible requests ([requestVisible]), newest first;
 *  2. albums whose earlier attempt failed temporarily and whose backoff has passed;
 *  3. the sweep over the rest of the library (albums with no embedded art and no cache row), which starts
 *     [sweepDelayMs] (10 s) after [start], so cold start is untouched.
 *
 * It does nothing until [start] and does nothing while [gate] says no; [gate] is checked before every request. With the
 * gate closed the worker just waits for [wake] (network came back, a setting changed, a new request): never a poll.
 * In-process only: whatever is left continues on the next app start. [dispatcher] is injected so tests drive time.
 *
 * Temporary failures are retried per album after 30 s, then 60 s, then given up until the next app start; three
 * failures in a row pause the whole queue for [PAUSE_AFTER_FAILURES_MS] so a server that is down is not hammered.
 */
class OnlineArtQueue(
    private val backend: OnlineArtBackend,
    private val gate: () -> Boolean,
    private val sweepSource: suspend () -> List<OnlineSweepAlbum>,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val sweepDelayMs: Long = SWEEP_DELAY_MS,
    private val clock: () -> Long = System::currentTimeMillis,
) : OnlineWorker {

    private class Retry(val album: OnlineQueueAlbum, val attempts: Int, val notBefore: Long)

    private val lock = Any()
    private val visible = ArrayDeque<OnlineQueueAlbum>()
    private val retries = LinkedHashMap<String, Retry>()
    private val handled = HashSet<String>()
    private val signal = Channel<Unit>(Channel.CONFLATED)

    @Volatile private var job: Job? = null
    @Volatile private var sweepReady = false
    @Volatile private var sweepEpoch = 0
    private var consecutiveFailures = 0

    /**
     * An album tile with no embedded art is on screen: look it up before the sweep, newest request first. Safe from any
     * thread; does nothing by itself while the queue is not started or the gate is closed.
     */
    fun requestVisible(album: OnlineQueueAlbum) {
        synchronized(lock) {
            if (album.key in handled) return
            // In retry backoff: the backoff decides when it is tried again, not the tile being on screen.
            if (retries[album.key]?.let { it.notBefore > clock() } == true) return
            visible.removeAll { it.key == album.key }
            visible.addFirst(album)
        }
        wake()
    }

    /**
     * "Clear online data" ran: forget what was handled, pending retries and queued requests, and walk the library again,
     * so albums that were looked up before can be queried again.
     */
    fun onCleared() {
        synchronized(lock) {
            handled.clear()
            retries.clear()
            visible.clear()
            sweepEpoch++
        }
        wake()
    }

    override fun wake() {
        signal.trySend(Unit)
    }

    override fun start() {
        synchronized(lock) {
            if (job?.isActive == true) return
            sweepReady = false
            job = scope.launch(dispatcher) {
                launch {
                    delay(sweepDelayMs)
                    sweepReady = true
                    wake()
                }
                runLoop()
            }
        }
    }

    override fun stop() {
        synchronized(lock) {
            job?.cancel()
            job = null
        }
    }

    private suspend fun runLoop() {
        var sweep: Iterator<OnlineSweepAlbum>? = null
        var seenEpoch = sweepEpoch
        while (true) {
            currentCoroutineContext().ensureActive()
            if (seenEpoch != sweepEpoch) {
                seenEpoch = sweepEpoch
                sweep = null
            }
            if (!gate()) {
                signal.receive()
                continue
            }
            if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                delay(PAUSE_AFTER_FAILURES_MS)
                consecutiveFailures = MAX_CONSECUTIVE_FAILURES - 1
                continue
            }
            val next = takeVisible() ?: takeDueRetry()
            if (next != null) {
                process(next)
                continue
            }
            if (sweepReady) {
                var found: OnlineQueueAlbum? = null
                try {
                    if (sweep == null) {
                        val albums = sweepSource()
                        // An empty library (no permission yet) is looked at again on the next wake.
                        sweep = albums.iterator().takeIf { albums.isNotEmpty() }
                    }
                    found = sweep?.let { nextFromSweep(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A broken library read or cache lookup never takes the app down; try the sweep again on the next wake.
                    sweep = null
                }
                if (found != null) {
                    process(found)
                    continue
                }
            }
            val retryIn = nextRetryDelay()
            if (retryIn == null) signal.receive() else withTimeoutOrNull(retryIn) { signal.receive() }
        }
    }

    private suspend fun nextFromSweep(iterator: Iterator<OnlineSweepAlbum>): OnlineQueueAlbum? {
        while (iterator.hasNext()) {
            currentCoroutineContext().ensureActive()
            // Stop as soon as the gate says no; the item stays unconsumed only for the one already taken.
            if (!gate()) return null
            val candidate = iterator.next()
            val key = candidate.album.key
            val isHandled = synchronized(lock) { key in handled || key in retries }
            if (isHandled) continue
            if (!wantsQuery(key)) continue
            if (candidate.hasEmbeddedArt()) continue
            return candidate.album
        }
        return null
    }

    private suspend fun wantsQuery(key: String): Boolean {
        val row = backend.rowFor(key)
        return shouldQueryOnlineAlbum(row?.status, row?.fetchedAt, clock())
    }

    private suspend fun process(album: OnlineQueueAlbum) {
        val outcome = try {
            attempt(album)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Anything unexpected (database, I/O, parsing) is just a failed attempt: backoff, then give up. Silent.
            OnlineFetchOutcome.Failed
        } ?: return
        record(album, outcome)
    }

    /** Runs one album; null when the cache already answers it (nothing to fetch). */
    private suspend fun attempt(album: OnlineQueueAlbum): OnlineFetchOutcome? {
        val key = album.key
        if (!wantsQuery(key)) {
            synchronized(lock) {
                handled += key
                retries.remove(key)
            }
            return null
        }
        return backend.fetch(key, album.local, gate)
    }

    private fun record(album: OnlineQueueAlbum, outcome: OnlineFetchOutcome) {
        val key = album.key
        when (outcome) {
            OnlineFetchOutcome.Done -> synchronized(lock) {
                consecutiveFailures = 0
                handled += key
                retries.remove(key)
            }
            OnlineFetchOutcome.Blocked -> synchronized(lock) {
                // Not a failure: first in line again once the gate reopens.
                visible.removeAll { it.key == key }
                visible.addFirst(album)
            }
            OnlineFetchOutcome.Failed -> synchronized(lock) {
                consecutiveFailures++
                val attempts = (retries[key]?.attempts ?: 0) + 1
                if (attempts >= MAX_ATTEMPTS) {
                    retries.remove(key)
                    handled += key
                } else {
                    val backoff = RETRY_BACKOFF_MS shl (attempts - 1)
                    retries[key] = Retry(album, attempts, clock() + backoff)
                }
            }
        }
    }

    private fun takeVisible(): OnlineQueueAlbum? = synchronized(lock) {
        // visible can hold a key whose retry is pending (Blocked re-adds); processing it is fine.
        visible.pollFirst()
    }

    private fun takeDueRetry(): OnlineQueueAlbum? = synchronized(lock) {
        val due = retries.values.firstOrNull { it.notBefore <= clock() } ?: return null
        due.album
    }

    private fun nextRetryDelay(): Long? = synchronized(lock) {
        val earliest = retries.values.minOfOrNull { it.notBefore } ?: return null
        (earliest - clock()).coerceAtLeast(1L)
    }

    companion object {
        /** The sweep starts this long after the queue starts (the app start): cold start is untouched. */
        const val SWEEP_DELAY_MS = 10_000L
        const val MAX_ATTEMPTS = 3
        const val RETRY_BACKOFF_MS = 30_000L
        const val MAX_CONSECUTIVE_FAILURES = 3
        const val PAUSE_AFTER_FAILURES_MS = 5 * 60_000L
    }
}
