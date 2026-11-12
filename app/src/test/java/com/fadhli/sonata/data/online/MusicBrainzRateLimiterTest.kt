package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [MusicBrainzRateLimiter] (i116-a, decision 6): at most one MusicBrainz request per second, process-wide.
 * Time is a fake clock; the fake sleep advances it, so no real delay happens.
 */
class MusicBrainzRateLimiterTest {

    private class FakeTime {
        var now = 0L
        val sleeps = mutableListOf<Long>()

        fun clock(): Long = now

        suspend fun sleep(ms: Long) {
            sleeps += ms
            now += ms
        }
    }

    @Test
    fun `the first call goes straight through`() = runTest {
        val time = FakeTime()
        val limiter = MusicBrainzRateLimiter(clock = time::clock, sleep = time::sleep)

        limiter.acquire()

        assertThat(time.sleeps).isEmpty()
    }

    @Test
    fun `a second call within one second waits out the rest of that second`() = runTest {
        val time = FakeTime()
        val limiter = MusicBrainzRateLimiter(clock = time::clock, sleep = time::sleep)
        limiter.acquire()

        time.now = 300L
        limiter.acquire()

        assertThat(time.sleeps).containsExactly(700L)
        assertThat(time.now).isEqualTo(1_000L)
    }

    @Test
    fun `a call exactly one second after the last one does not wait`() = runTest {
        val time = FakeTime()
        val limiter = MusicBrainzRateLimiter(clock = time::clock, sleep = time::sleep)
        limiter.acquire()

        time.now = 1_000L
        limiter.acquire()

        assertThat(time.sleeps).isEmpty()
    }

    @Test
    fun `a call after a long pause does not wait`() = runTest {
        val time = FakeTime()
        val limiter = MusicBrainzRateLimiter(clock = time::clock, sleep = time::sleep)
        limiter.acquire()

        time.now = 60_000L
        limiter.acquire()

        assertThat(time.sleeps).isEmpty()
    }

    @Test
    fun `concurrent callers share one limiter and are spaced one second apart`() = runTest {
        val time = FakeTime()
        val limiter = MusicBrainzRateLimiter(clock = time::clock, sleep = time::sleep)

        val finishedAt = listOf(
            async { limiter.acquire(); time.now },
            async { limiter.acquire(); time.now },
            async { limiter.acquire(); time.now },
        ).map { it.await() }

        assertThat(finishedAt).containsExactly(0L, 1_000L, 2_000L).inOrder()
    }
}
