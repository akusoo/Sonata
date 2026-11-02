package com.fadhli.sonata.ui.crash

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.crash.CrashReportStore
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [CrashReportViewModel], which reads the one saved crash report off the main thread, keeps its text in
 * memory, deletes the file at once so the dialog never comes back, and clears the text when the dialog is dismissed.
 *
 * Contract under test: `CrashReportViewModel(store: CrashReportStore, ioDispatcher: CoroutineDispatcher)`, with
 * `report: StateFlow<String?>` and `load()` / `onDismiss()` as public functions. The constructor does not load by
 * itself; the screen calls `load()` once at start.
 */
class CrashReportViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sampleReport = "Sonata crash report\nversion: 1.4.2 (142)\n\njava.lang.IllegalStateException: message removed\n"

    private fun viewModel(store: CrashReportStore) =
        CrashReportViewModel(store = store, ioDispatcher = mainDispatcherRule.dispatcher)

    @Test
    fun `no stored report leaves report null and never deletes anything`() = runTest(mainDispatcherRule.dispatcher) {
        val store = mockk<CrashReportStore>(relaxed = true) {
            every { read() } returns null
        }
        val viewModel = viewModel(store)

        viewModel.report.test {
            assertThat(awaitItem()).isNull()

            viewModel.load()
            testScheduler.advanceUntilIdle()

            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 0) { store.delete() }
    }

    @Test
    fun `stored report is exposed and deleted exactly once on load`() = runTest(mainDispatcherRule.dispatcher) {
        val store = mockk<CrashReportStore>(relaxed = true) {
            every { read() } returns sampleReport
        }
        val viewModel = viewModel(store)

        viewModel.report.test {
            assertThat(awaitItem()).isNull()

            viewModel.load()
            testScheduler.advanceUntilIdle()

            assertThat(awaitItem()).isEqualTo(sampleReport)
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) { store.delete() }
    }

    @Test
    fun `onDismiss clears the report to null without deleting again`() = runTest(mainDispatcherRule.dispatcher) {
        val store = mockk<CrashReportStore>(relaxed = true) {
            every { read() } returns sampleReport
        }
        val viewModel = viewModel(store)

        viewModel.report.test {
            assertThat(awaitItem()).isNull()

            viewModel.load()
            testScheduler.advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(sampleReport)

            viewModel.onDismiss()

            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) { store.delete() }
    }

    @Test
    fun `a second load after the report was deleted leaves report null`() = runTest(mainDispatcherRule.dispatcher) {
        // The first read sees the report; once it is deleted the store reads back null.
        val store = mockk<CrashReportStore>(relaxed = true) {
            every { read() } returns sampleReport andThen null
        }
        val viewModel = viewModel(store)

        viewModel.report.test {
            assertThat(awaitItem()).isNull()

            viewModel.load()
            testScheduler.advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(sampleReport)

            viewModel.load()
            testScheduler.advanceUntilIdle()

            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) { store.delete() }
    }

    @Test
    fun `loadOnce reads the store only on the first call`() = runTest(mainDispatcherRule.dispatcher) {
        val store = mockk<CrashReportStore>(relaxed = true) {
            every { read() } returnsMany listOf(sampleReport, null)
        }
        val viewModel = viewModel(store)

        viewModel.loadOnce()
        testScheduler.advanceUntilIdle()
        viewModel.loadOnce()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.report.value).isEqualTo(sampleReport)
        verify(exactly = 1) { store.read() }
        verify(exactly = 1) { store.delete() }
    }
}
