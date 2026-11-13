package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import org.junit.Test

/** The queue on a fake backend and a test dispatcher: priority, one in flight, the gate, the 10 s sweep delay. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnlineArtQueueTest {

    private class FakeBackend : OnlineArtBackend {
        val rows = mutableMapOf<String, OnlineArtRow>()
        val fetched = mutableListOf<String>()
        var inFlight = 0
        var maxInFlight = 0
        var outcome: (String) -> OnlineFetchOutcome = { OnlineFetchOutcome.Done }
        var work: suspend () -> Unit = {}
        var throwFor: (String) -> Throwable? = { null }

        override suspend fun rowFor(albumKey: String) = rows[albumKey]

        override suspend fun fetch(albumKey: String, album: LocalAlbumForMatch, allowed: () -> Boolean): OnlineFetchOutcome {
            inFlight++
            maxInFlight = maxOf(maxInFlight, inFlight)
            fetched += albumKey
            throwFor(albumKey)?.let { inFlight--; throw it }
            work()
            inFlight--
            val result = outcome(albumKey)
            if (result == OnlineFetchOutcome.Done) rows[albumKey] = OnlineArtRow(OnlineArtStatus.FOUND, 0L)
            return result
        }
    }

    private fun album(name: String) = OnlineQueueAlbum(name, LocalAlbumForMatch(name, "artist", 10))

    private fun sweepAlbum(name: String, hasArt: Boolean = false) = OnlineSweepAlbum(album(name)) { hasArt }

    private class Harness(
        backend: FakeBackend,
        sweep: List<OnlineSweepAlbum> = emptyList(),
        var allowed: Boolean = true,
        var sweepFailure: Throwable? = null,
    ) {
        val scope = TestScope()
        var sweepLoads = 0
        val queue = OnlineArtQueue(
            backend = backend,
            gate = { allowed },
            sweepSource = { sweepLoads++; sweepFailure?.let { throw it }; sweep },
            scope = scope,
            dispatcher = StandardTestDispatcher(scope.testScheduler),
            clock = { scope.currentTime },
        )
    }

    /** i116-c: a REMOVED album is never looked up again, even when the user is looking at it. */
    @Test
    fun `a REMOVED album is never requested, not even when it is visible`() {
        val backend = FakeBackend()
        backend.rows["removed"] = OnlineArtRow(OnlineArtStatus.REMOVED, 0L)
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("removed"))

        h.scope.advanceTimeBy(60_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).isEmpty()
    }

    @Test
    fun `nothing is requested before the queue is started, whatever is queued`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s")))
        h.queue.requestVisible(album("v"))

        h.scope.advanceTimeBy(60_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).isEmpty()
    }

    @Test
    fun `with the gate closed (switch off) no request is made and the library is not even walked`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s")), allowed = false)
        h.queue.start()
        h.queue.requestVisible(album("v"))

        h.scope.advanceTimeBy(120_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).isEmpty()
        assertThat(h.sweepLoads).isEqualTo(0)
        h.queue.stop()
    }

    @Test
    fun `visible requests are served newest first and one at a time`() {
        val backend = FakeBackend().apply { work = { kotlinx.coroutines.delay(100) } }
        val h = Harness(backend)
        h.queue.requestVisible(album("a"))
        h.queue.requestVisible(album("b"))
        h.queue.requestVisible(album("c"))
        h.queue.start()

        h.scope.advanceTimeBy(1_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("c", "b", "a").inOrder()
        assertThat(backend.maxInFlight).isEqualTo(1)
        h.queue.stop()
    }

    @Test
    fun `a repeated request moves the album to the front instead of queueing it twice`() {
        val backend = FakeBackend()
        val h = Harness(backend)
        h.queue.requestVisible(album("a"))
        h.queue.requestVisible(album("b"))
        h.queue.requestVisible(album("a"))
        h.queue.start()

        h.scope.advanceTimeBy(1_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("a", "b").inOrder()
        h.queue.stop()
    }

    @Test
    fun `visible requests run before the sweep, and the sweep waits 10 seconds`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s1"), sweepAlbum("s2")))
        h.queue.start()
        h.queue.requestVisible(album("v"))

        h.scope.advanceTimeBy(9_999)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("v")
        assertThat(h.sweepLoads).isEqualTo(0)

        h.scope.advanceTimeBy(1)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("v", "s1", "s2").inOrder()
        h.queue.stop()
    }

    @Test
    fun `the sweep skips albums with embedded art and albums that already have a row`() {
        val backend = FakeBackend()
        backend.rows["cached"] = OnlineArtRow(OnlineArtStatus.FOUND, 0L)
        val h = Harness(
            backend,
            listOf(sweepAlbum("art", hasArt = true), sweepAlbum("cached"), sweepAlbum("todo")),
        )
        h.queue.start()

        h.scope.advanceTimeBy(10_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("todo")
        h.queue.stop()
    }

    @Test
    fun `a NOT_FOUND album older than 90 days is swept again`() {
        val backend = FakeBackend()
        backend.rows["old"] = OnlineArtRow(OnlineArtStatus.NOT_FOUND, -ONLINE_NOT_FOUND_RETRY_AGE_MS)
        val h = Harness(backend, listOf(sweepAlbum("old")))
        h.queue.start()

        h.scope.advanceTimeBy(10_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("old")
        h.queue.stop()
    }

    @Test
    fun `the sweep stops when the gate closes and continues when it reopens and the queue is woken`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s1"), sweepAlbum("s2"), sweepAlbum("s3")))
        backend.work = { if (backend.fetched.size == 1) h.allowed = false }
        h.queue.start()

        h.scope.advanceTimeBy(30_000)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("s1")

        h.allowed = true
        h.queue.wake()
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("s1", "s2", "s3").inOrder()
        h.queue.stop()
    }

    @Test
    fun `a blocked fetch is not a failure and is retried first once the gate reopens`() {
        val backend = FakeBackend()
        var blockOnce = true
        backend.outcome = { if (blockOnce) { blockOnce = false; OnlineFetchOutcome.Blocked } else OnlineFetchOutcome.Done }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("a"))
        h.scope.runCurrent()

        h.queue.wake()
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("a", "a").inOrder()
        h.queue.stop()
    }

    @Test
    fun `a temporary failure is retried after a backoff, not in a tight loop`() {
        val backend = FakeBackend()
        var failures = 1
        backend.outcome = { if (failures-- > 0) OnlineFetchOutcome.Failed else OnlineFetchOutcome.Done }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("a"))

        h.scope.advanceTimeBy(29_999)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a")

        h.scope.advanceTimeBy(1)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a", "a").inOrder()
        h.queue.stop()
    }

    @Test
    fun `an album that keeps failing is given up after three attempts`() {
        val backend = FakeBackend().apply { outcome = { OnlineFetchOutcome.Failed } }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("a"))

        h.scope.advanceTimeBy(10 * 60_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("a", "a", "a")
        h.queue.stop()
    }

    @Test
    fun `stop ends the work and a later start with the gate closed does nothing`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s")))
        h.queue.start()
        h.queue.stop()

        h.scope.advanceTimeBy(60_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).isEmpty()
    }

    @Test
    fun `starting twice runs one worker`() {
        val backend = FakeBackend()
        val h = Harness(backend)
        h.queue.start()
        h.queue.start()
        h.queue.requestVisible(album("a"))

        h.scope.advanceUntilIdle()
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("a")
        assertThat(backend.maxInFlight).isEqualTo(1)
        h.queue.stop()
    }

    @Test
    fun `a backend that throws is a failed attempt, the loop survives and later albums are processed`() {
        val backend = FakeBackend().apply {
            throwFor = { if (it == "bad") android.database.sqlite.SQLiteException("disk") else null }
        }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("good"))
        h.queue.requestVisible(album("bad"))

        h.scope.advanceTimeBy(10 * 60_000)
        h.scope.runCurrent()
        h.queue.requestVisible(album("later"))
        h.scope.runCurrent()

        assertThat(backend.fetched.count { it == "bad" }).isEqualTo(3)
        assertThat(backend.fetched).containsAtLeast("good", "later")
        h.queue.stop()
    }

    @Test
    fun `a backend that throws RuntimeException does not stop the next visible album`() {
        val backend = FakeBackend().apply { throwFor = { if (it == "bad") RuntimeException("boom") else null } }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("a"))
        h.queue.requestVisible(album("bad"))

        h.scope.advanceTimeBy(1_000)
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("bad", "a").inOrder()
        h.queue.stop()
    }

    @Test
    fun `a sweep source that throws does not kill the loop`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s")), sweepFailure = IllegalStateException("cursor"))
        h.queue.start()

        h.scope.advanceTimeBy(10_000)
        h.scope.runCurrent()
        h.queue.requestVisible(album("v"))
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("v")
        h.queue.stop()
    }

    @Test
    fun `onCleared lets already handled albums be queried again and the sweep walk again`() {
        val backend = FakeBackend()
        val h = Harness(backend, listOf(sweepAlbum("s")))
        h.queue.start()
        h.queue.requestVisible(album("a"))
        h.scope.advanceTimeBy(10_000)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a", "s").inOrder()
        assertThat(h.sweepLoads).isEqualTo(1)

        h.queue.requestVisible(album("a"))
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a", "s").inOrder()

        backend.rows.clear()
        h.queue.onCleared()
        h.queue.requestVisible(album("a"))
        h.scope.runCurrent()

        assertThat(backend.fetched).containsExactly("a", "s", "a", "s").inOrder()
        assertThat(h.sweepLoads).isEqualTo(2)
        h.queue.stop()
    }

    @Test
    fun `a visible request for an album in retry backoff is ignored until the backoff passes`() {
        val backend = FakeBackend().apply { outcome = { OnlineFetchOutcome.Failed } }
        val h = Harness(backend)
        h.queue.start()
        h.queue.requestVisible(album("a"))
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a")

        h.queue.requestVisible(album("a"))
        h.scope.advanceTimeBy(29_000)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a")

        h.scope.advanceTimeBy(1_000)
        h.scope.runCurrent()
        assertThat(backend.fetched).containsExactly("a", "a").inOrder()
        h.queue.stop()
    }
}
