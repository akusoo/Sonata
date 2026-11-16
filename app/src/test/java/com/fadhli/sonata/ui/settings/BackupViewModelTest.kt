package com.fadhli.sonata.ui.settings

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.backup.BackupCount
import com.fadhli.sonata.data.backup.BackupData
import com.fadhli.sonata.data.backup.BackupPreview
import com.fadhli.sonata.data.backup.BackupPreviewResult
import com.fadhli.sonata.data.backup.BackupReadError
import com.fadhli.sonata.data.backup.BackupRestoreMode
import com.fadhli.sonata.data.backup.noSettings
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/**
 * [BackupViewModel] (i99): the Settings backup and restore flows. The data layer is mocked at [BackupActions] (the
 * seam the ViewModel depends on); the system pickers are the lambdas the UI passes in. File reads and writes run on
 * the MainDispatcherRule dispatcher, so `runTest` drives them.
 */
class BackupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val actions = mockk<BackupActions>()

    private val november = LocalDate.of(2026, 11, 2)

    private fun newViewModel(today: LocalDate = november) = BackupViewModel(
        actions = actions,
        ioDispatcher = mainDispatcherRule.dispatcher,
        nowProvider = { today },
    )

    /** A readable backup whose favorites are [matched] found and [notFound] missing; nothing else in the file. */
    private fun preview(matched: Int = 3, notFound: Int = 1) = BackupPreview(
        data = BackupData(
            createdAt = 1_700_000_000_000L,
            appVersionCode = 131,
            tracks = emptyList(),
            favorites = emptyList(),
            playlists = emptyList(),
            ratings = emptyList(),
            playCounts = emptyList(),
            listens = emptyList(),
            settings = noSettings(),
        ),
        resolved = emptyMap(),
        tracks = BackupCount(0, 0),
        favorites = BackupCount(matched, notFound),
        playlistCount = 0,
        playlistTracks = BackupCount(0, 0),
        ratings = BackupCount(0, 0),
        playCounts = BackupCount(0, 0),
        listens = BackupCount(0, 0),
        hasSettings = false,
    )

    // --- create a backup ---

    @Test
    fun `initial state is Idle`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = newViewModel()

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(BackupUiState.Idle)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `create click emits the suggested file name for today, and builds nothing until a place is picked`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = newViewModel()

            viewModel.onCreateBackupClicked()
            testScheduler.advanceUntilIdle()

            viewModel.createRequests.test {
                assertThat(awaitItem()).isEqualTo("sonata-backup-2026-11-02.json")
                cancelAndIgnoreRemainingEvents()
            }
            coVerify(exactly = 0) { actions.export() }
        }

    @Test
    fun `the suggested file name zero-pads a single-digit month and day`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = newViewModel(today = LocalDate.of(2027, 1, 5))

        viewModel.onCreateBackupClicked()
        testScheduler.advanceUntilIdle()

        viewModel.createRequests.test {
            assertThat(awaitItem()).isEqualTo("sonata-backup-2027-01-05.json")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `writing the backup to the picked place emits Exported`() = runTest(mainDispatcherRule.dispatcher) {
        val bytes = """{"format":"sonata-backup","version":1}""".toByteArray()
        coEvery { actions.export() } returns bytes
        val viewModel = newViewModel()
        var written: ByteArray? = null

        viewModel.onCreateBackupClicked()
        viewModel.onBackupDestinationPicked { written = it }
        testScheduler.advanceUntilIdle()

        assertThat(written?.toList()).isEqualTo(bytes.toList())
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.Exported)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a backup that cannot be built emits ExportFailed and writes no file`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { actions.export() } throws IOException("database locked")
        val viewModel = newViewModel()
        var writes = 0

        viewModel.onCreateBackupClicked()
        viewModel.onBackupDestinationPicked { writes++ }
        testScheduler.advanceUntilIdle()

        assertThat(writes).isEqualTo(0)
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.ExportFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a place that cannot be written emits ExportFailed`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { actions.export() } returns "{}".toByteArray()
        val viewModel = newViewModel()

        viewModel.onCreateBackupClicked()
        viewModel.onBackupDestinationPicked { throw IOException("read-only location") }
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.ExportFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- restore: reading the picked file ---

    @Test
    fun `picking a backup reads it and shows its preview, and applies nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val bytes = ByteArray(4) { 1 }
        val previewResult = preview(matched = 3, notFound = 1)
        coEvery { actions.preview(bytes) } returns BackupPreviewResult.Ready(previewResult)
        val viewModel = newViewModel()

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(BackupUiState.Idle)
            viewModel.onRestoreFilePicked { bytes }
            assertThat(awaitItem()).isEqualTo(BackupUiState.Reading)
            assertThat(awaitItem()).isEqualTo(BackupUiState.Preview(previewResult))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 0) { actions.apply(any(), any()) }
    }

    @Test
    fun `a file that is not a readable backup emits PreviewFailed with its error and stays Idle`() =
        runTest(mainDispatcherRule.dispatcher) {
            coEvery { actions.preview(any()) } returns
                BackupPreviewResult.Failed(BackupReadError.NOT_A_BACKUP, "not a Sonata backup")
            val viewModel = newViewModel()

            viewModel.onRestoreFilePicked { ByteArray(0) }
            testScheduler.advanceUntilIdle()

            viewModel.messages.test {
                assertThat(awaitItem()).isEqualTo(BackupMessage.PreviewFailed(BackupReadError.NOT_A_BACKUP))
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
            coVerify(exactly = 0) { actions.apply(any(), any()) }
        }

    @Test
    fun `every kind of unreadable backup keeps its own PreviewFailed error`() = runTest(mainDispatcherRule.dispatcher) {
        BackupReadError.values().forEach { error ->
            coEvery { actions.preview(any()) } returns BackupPreviewResult.Failed(error, "message")
            val viewModel = newViewModel()

            viewModel.onRestoreFilePicked { ByteArray(0) }
            testScheduler.advanceUntilIdle()

            viewModel.messages.test {
                assertThat(awaitItem()).isEqualTo(BackupMessage.PreviewFailed(error))
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `a backup file that cannot be read emits RestoreFailed, stays Idle and never previews`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = newViewModel()

            viewModel.onRestoreFilePicked { throw IOException("unreadable") }
            testScheduler.advanceUntilIdle()

            viewModel.messages.test {
                assertThat(awaitItem()).isEqualTo(BackupMessage.RestoreFailed)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
            coVerify(exactly = 0) { actions.preview(any()) }
        }

    // --- restore: Merge (merge) and Replace (replace) ---

    @Test
    fun `Merge applies the backup in merge mode at once, with no second step`() = runTest(mainDispatcherRule.dispatcher) {
        val previewResult = preview()
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(previewResult)
        coEvery { actions.apply(any(), any()) } just Runs
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onMergeClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { actions.apply(previewResult, BackupRestoreMode.MERGE) }
        coVerify(exactly = 0) { actions.apply(any(), BackupRestoreMode.REPLACE) }
        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.Restored(BackupRestoreMode.MERGE))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Replace asks for confirmation first and applies nothing yet`() = runTest(mainDispatcherRule.dispatcher) {
        val previewResult = preview()
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(previewResult)
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onReplaceClick()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.ConfirmReplace(previewResult))
        coVerify(exactly = 0) { actions.apply(any(), any()) }
    }

    @Test
    fun `confirming Replace applies the backup in replace mode, and only that`() = runTest(mainDispatcherRule.dispatcher) {
        val previewResult = preview()
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(previewResult)
        coEvery { actions.apply(any(), any()) } just Runs
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onReplaceClick()
        viewModel.onReplaceConfirm()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { actions.apply(previewResult, BackupRestoreMode.REPLACE) }
        coVerify(exactly = 0) { actions.apply(any(), BackupRestoreMode.MERGE) }
        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.Restored(BackupRestoreMode.REPLACE))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `confirm from the preview does nothing, so replacing always goes through Replace first`() =
        runTest(mainDispatcherRule.dispatcher) {
            val previewResult = preview()
            coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(previewResult)
            val viewModel = newViewModel()

            viewModel.onRestoreFilePicked { ByteArray(0) }
            testScheduler.advanceUntilIdle()
            viewModel.onReplaceConfirm()
            testScheduler.advanceUntilIdle()

            coVerify(exactly = 0) { actions.apply(any(), any()) }
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Preview(previewResult))
        }

    @Test
    fun `Merge and Replace do nothing when no preview is open`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = newViewModel()

        viewModel.onMergeClick()
        viewModel.onReplaceClick()
        viewModel.onReplaceConfirm()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 0) { actions.apply(any(), any()) }
        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
    }

    // --- restore: cancel ---

    @Test
    fun `cancelling the preview clears it and applies nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(preview())
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onRestoreCancel()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
        coVerify(exactly = 0) { actions.apply(any(), any()) }
    }

    @Test
    fun `cancelling the replace confirmation clears it and applies nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(preview())
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onReplaceClick()
        viewModel.onRestoreCancel()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
        coVerify(exactly = 0) { actions.apply(any(), any()) }
    }

    // --- restore: failures while applying ---

    @Test
    fun `a merge that fails emits RestoreFailed and clears the preview`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(preview())
        coEvery { actions.apply(any(), BackupRestoreMode.MERGE) } throws IOException("disk full")
        val viewModel = newViewModel()

        viewModel.onRestoreFilePicked { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onMergeClick()
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(BackupMessage.RestoreFailed)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
    }

    @Test
    fun `a replace that fails after confirmation emits RestoreFailed and clears the state`() =
        runTest(mainDispatcherRule.dispatcher) {
            coEvery { actions.preview(any()) } returns BackupPreviewResult.Ready(preview())
            coEvery { actions.apply(any(), BackupRestoreMode.REPLACE) } throws IOException("disk full")
            val viewModel = newViewModel()

            viewModel.onRestoreFilePicked { ByteArray(0) }
            testScheduler.advanceUntilIdle()
            viewModel.onReplaceClick()
            viewModel.onReplaceConfirm()
            testScheduler.advanceUntilIdle()

            viewModel.messages.test {
                assertThat(awaitItem()).isEqualTo(BackupMessage.RestoreFailed)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState.Idle)
        }
}
