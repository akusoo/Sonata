package com.fadhli.sonata.ui.library

import app.cash.turbine.test
import com.fadhli.sonata.data.library.LibraryRescanner
import com.fadhli.sonata.data.library.RescanResult
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

/** The shared rescan path (i14, moved here in i15-a): one in-flight guard and one result channel for Library and Settings. */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRescanCoordinatorTest {

    @Test
    fun rescan_emitsTheScannerResult() = runTest {
        val rescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } returns RescanResult(pathsSent = 3, timedOut = false)
        }
        val coordinator = LibraryRescanCoordinator(rescanner, this)

        coordinator.results.test {
            coordinator.rescan()
            assertThat(awaitItem()).isEqualTo(RescanResult(pathsSent = 3, timedOut = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun isRescanning_isTrueWhileTheScanRunsAndFalseAfter() = runTest {
        val gate = CompletableDeferred<Unit>()
        val rescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } coAnswers {
                gate.await()
                RescanResult(pathsSent = 1, timedOut = false)
            }
        }
        val coordinator = LibraryRescanCoordinator(rescanner, this)

        coordinator.isRescanning.test {
            assertThat(awaitItem()).isFalse()
            coordinator.rescan()
            assertThat(awaitItem()).isTrue()
            gate.complete(Unit)
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rescan_whileOneIsRunning_isIgnored() = runTest {
        val gate = CompletableDeferred<Unit>()
        val rescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } coAnswers {
                gate.await()
                RescanResult(pathsSent = 1, timedOut = false)
            }
        }
        val coordinator = LibraryRescanCoordinator(rescanner, this)

        coordinator.rescan()
        coordinator.rescan()
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { rescanner.rescan() }
    }

    @Test
    fun rescan_canRunAgainOnceThePreviousScanFinished() = runTest {
        val rescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } returns RescanResult(pathsSent = 1, timedOut = false)
        }
        val coordinator = LibraryRescanCoordinator(rescanner, this)

        coordinator.rescan()
        testScheduler.advanceUntilIdle()
        coordinator.rescan()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 2) { rescanner.rescan() }
    }

    @Test
    fun scannerFailure_reportsATimeoutResult_andClearsTheFlag() = runTest {
        val rescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } throws IOException("storage gone")
        }
        val coordinator = LibraryRescanCoordinator(rescanner, this)

        coordinator.results.test {
            coordinator.rescan()
            assertThat(awaitItem()).isEqualTo(RescanResult(pathsSent = 0, timedOut = true))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(coordinator.isRescanning.value).isFalse()
    }
}
