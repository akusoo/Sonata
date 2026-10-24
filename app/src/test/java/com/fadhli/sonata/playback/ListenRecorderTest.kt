package com.fadhli.sonata.playback

import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.listen.ListenSource
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import com.google.common.truth.Truth.assertThat

/**
 * [ListenRecorder] turns the tracker's calls into ordered, best-effort writes on the application scope,
 * and [ListenRecorder.close] ends its consumer after draining what was queued (the service closes it
 * in onDestroy so a recreated service does not leave one suspended coroutine behind per cycle).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ListenRecorderTest {

    @Test
    fun `an instance's insert lands before its progress updates`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val repository = mockk<ListenRepository>()
        coEvery { repository.start(any(), any(), any(), any()) } returns 7L
        coEvery { repository.updateProgress(any(), any(), any()) } returns Unit
        val recorder = ListenRecorder(repository, scope, StandardTestDispatcher(testScheduler))

        recorder.onStart(trackId = 3L, startedAt = 1_000L, durationMs = 200_000L, source = ListenSource.USER)
        recorder.onProgress(listenedMs = 12_000L, durationMs = 200_000L)
        recorder.onProgress(listenedMs = 31_000L, durationMs = 200_000L)
        advanceUntilIdle()

        coVerifyOrder {
            repository.start(3L, 1_000L, 200_000L, ListenSource.USER)
            repository.updateProgress(7L, 12_000L, 200_000L)
            repository.updateProgress(7L, 31_000L, 200_000L)
        }
    }

    @Test
    fun `close drains the queued final write and then ends the consumer`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val repository = mockk<ListenRepository>()
        coEvery { repository.start(any(), any(), any(), any()) } returns 7L
        coEvery { repository.updateProgress(any(), any(), any()) } returns Unit
        val recorder = ListenRecorder(repository, scope, StandardTestDispatcher(testScheduler))

        recorder.onStart(trackId = 3L, startedAt = 1_000L, durationMs = null, source = ListenSource.QUEUE)
        recorder.onProgress(listenedMs = 45_000L, durationMs = null)
        recorder.close()
        advanceUntilIdle()

        coVerifyOrder {
            repository.start(3L, 1_000L, null, ListenSource.QUEUE)
            repository.updateProgress(7L, 45_000L, null)
        }
        assertThat(scope.coroutineContext[Job]!!.children.toList()).isEmpty()
    }

    @Test
    fun `a failed insert drops that instance's updates instead of writing to another row`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val repository = mockk<ListenRepository>()
        coEvery { repository.start(any(), any(), any(), any()) } throws IllegalStateException("disk full")
        coEvery { repository.updateProgress(any(), any(), any()) } returns Unit
        val recorder = ListenRecorder(repository, scope, StandardTestDispatcher(testScheduler))

        recorder.onStart(trackId = 3L, startedAt = 1_000L, durationMs = null, source = ListenSource.QUEUE)
        recorder.onProgress(listenedMs = 5_000L, durationMs = null)
        recorder.close()
        advanceUntilIdle()

        io.mockk.coVerify(exactly = 0) { repository.updateProgress(any(), any(), any()) }
    }
}
