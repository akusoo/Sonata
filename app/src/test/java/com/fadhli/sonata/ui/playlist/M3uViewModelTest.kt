package com.fadhli.sonata.ui.playlist

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.m3u.ImportMode
import com.fadhli.sonata.data.m3u.ImportPreview
import com.fadhli.sonata.data.m3u.M3uExporter
import com.fadhli.sonata.data.m3u.M3uImporter
import com.fadhli.sonata.data.m3u.m3uTrack
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * [M3uViewModel] (i55-b): the import preview, the name-conflict choices, N = 0, the not-found list, and the export
 * messages. Importer, exporter and repository are mocked at their boundary; the file pickers are the lambdas the UI
 * passes in. The ViewModel's file reads run on the MainDispatcherRule dispatcher, so `runTest` drives them.
 */
class M3uViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val importer = mockk<M3uImporter>()
    private val exporter = mockk<M3uExporter>()
    private val playlistRepository = mockk<PlaylistRepository>()

    private val twoTracks: List<Track> = listOf(m3uTrack(1L, title = "One"), m3uTrack(2L, title = "Two"))
    private val threeTracks: List<Track> = listOf(m3uTrack(1L), m3uTrack(2L), m3uTrack(3L))

    @Before
    fun setUp() {
        // No playlist has any name unless a test says otherwise; saves succeed with a fixed id.
        coEvery { playlistRepository.playlistByName(any()) } returns null
        coEvery { importer.save(any(), any()) } returns 42L
    }

    private fun newViewModel() = M3uViewModel(
        importer = importer,
        exporter = exporter,
        playlistRepository = playlistRepository,
        ioDispatcher = mainDispatcherRule.dispatcher,
    )

    private fun preview(
        name: String = "Road Trip",
        matched: List<Track> = twoTracks,
        notFound: List<String> = emptyList(),
        existingPlaylistId: Long? = null,
    ) = ImportPreview(
        name = name,
        matched = matched,
        notFound = notFound,
        duplicates = 0,
        existingPlaylistId = existingPlaylistId,
    )

    private fun playlist(id: Long, name: String) = PlaylistEntity(id = id, name = name, createdAt = 1L)

    // --- preview from a picked file ---

    @Test
    fun `initial state is Idle`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = newViewModel()

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(M3uUiState.Idle)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `picking a file reads it, shows its preview and prefills the name`() = runTest(mainDispatcherRule.dispatcher) {
        val bytes = "#EXTM3U\n".toByteArray()
        val previewResult = preview(name = "Road Trip", notFound = listOf("lost.mp3"))
        coEvery { importer.preview(bytes, "Road Trip.m3u") } returns previewResult
        val viewModel = newViewModel()

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(M3uUiState.Idle)
            viewModel.onImportFilePicked("Road Trip.m3u") { bytes }
            assertThat(awaitItem()).isEqualTo(M3uUiState.Reading)
            assertThat(awaitItem()).isEqualTo(M3uUiState.Preview(previewResult))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.nameText).isEqualTo("Road Trip")
    }

    @Test
    fun `a file that cannot be read emits the import error and stays Idle`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Broken.m3u") { throw IOException("unreadable") }
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.ImportFailed)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
        coVerify(exactly = 0) { importer.preview(any(), any()) }
    }

    // --- N = 0 ---

    @Test
    fun `a file with no songs on the phone is the NoSongs state, and import does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val empty = preview(matched = emptyList(), notFound = listOf("a.mp3", "b.mp3"))
        coEvery { importer.preview(any(), any()) } returns empty
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Empty.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.NoSongs(empty))

        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { importer.save(any(), any()) }
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.NoSongs(empty))
    }

    @Test
    fun `closing the NoSongs state returns to Idle and writes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { importer.preview(any(), any()) } returns preview(matched = emptyList())
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Empty.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportCancel()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
        coVerify(exactly = 0) { importer.save(any(), any()) }
    }

    // --- blank name ---

    @Test
    fun `a blank name blocks import and writes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val previewResult = preview()
        coEvery { importer.preview(any(), any()) } returns previewResult
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onNameChange("   ")
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Preview(previewResult))
        coVerify(exactly = 0) { importer.save(any(), any()) }
    }

    // --- not-found list ---

    @Test
    fun `the not-found list shows the first 20 lines, then the count of the rest`() = runTest(mainDispatcherRule.dispatcher) {
        val notFound = (1..25).map { "music/missing$it.mp3" }
        coEvery { importer.preview(any(), any()) } returns preview(notFound = notFound)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value as M3uUiState.Preview
        assertThat(state.notFoundShown).isEqualTo(notFound.take(20))
        assertThat(state.notFoundMore).isEqualTo(5)
    }

    @Test
    fun `a not-found list of exactly 20 lines has no +K more`() = runTest(mainDispatcherRule.dispatcher) {
        val notFound = (1..20).map { "music/missing$it.mp3" }
        coEvery { importer.preview(any(), any()) } returns preview(notFound = notFound)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value as M3uUiState.Preview
        assertThat(state.notFoundShown).isEqualTo(notFound)
        assertThat(state.notFoundMore).isEqualTo(0)
    }

    // --- import without a conflict ---

    @Test
    fun `import without a name conflict creates the playlist and emits the snackbar`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip")
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { importer.save(match { it.name == "Road Trip" && it.matched == twoTracks }, ImportMode.NEW) }
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Imported(songCount = 2, playlistName = "Road Trip"))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
    }

    @Test
    fun `the name is trimmed before it is looked up and saved`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip")
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onNameChange("  Mix  ")
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) { playlistRepository.playlistByName("Mix") }
        coVerify(exactly = 1) { importer.save(match { it.name == "Mix" }, ImportMode.NEW) }
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Imported(songCount = 2, playlistName = "Mix"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a save that throws emits the import error and returns to Idle`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip")
        coEvery { importer.save(any(), any()) } throws RuntimeException("playlist was deleted")
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.ImportFailed)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
    }

    @Test
    fun `cancelling the preview writes nothing and emits nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip")
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportCancel()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
        coVerify(exactly = 0) { importer.save(any(), any()) }
        viewModel.messages.test { expectNoEvents() }
    }

    // --- name conflict ---

    @Test
    fun `a name that matches an existing playlist asks first and writes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.playlistByName("Road Trip") } returns playlist(9L, "Road Trip")
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip", existingPlaylistId = 9L)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value)
            .isEqualTo(M3uUiState.NameConflict(preview(name = "Road Trip", existingPlaylistId = 9L)))
        coVerify(exactly = 0) { importer.save(any(), any()) }
    }

    @Test
    fun `a name that differs only in case from an existing playlist is a conflict`() = runTest(mainDispatcherRule.dispatcher) {
        // The repository compares case-insensitively; the ViewModel must trust its answer.
        coEvery { playlistRepository.playlistByName("road trip") } returns playlist(9L, "Road Trip")
        coEvery { importer.preview(any(), any()) } returns preview(name = "road trip")
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("road trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value)
            .isEqualTo(M3uUiState.NameConflict(preview(name = "road trip", existingPlaylistId = 9L)))
        coVerify(exactly = 0) { importer.save(any(), any()) }
    }

    @Test
    fun `replace saves over the existing playlist with REPLACE and emits the snackbar`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.playlistByName("Road Trip") } returns playlist(9L, "Road Trip")
        coEvery { importer.preview(any(), any()) } returns preview(name = "Road Trip", existingPlaylistId = 9L)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()
        viewModel.onReplaceClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) {
            importer.save(match { it.existingPlaylistId == 9L && it.name == "Road Trip" }, ImportMode.REPLACE)
        }
        coVerify(exactly = 0) { importer.save(any(), ImportMode.NEW) }
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Imported(songCount = 2, playlistName = "Road Trip"))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Idle)
    }

    @Test
    fun `keep both saves as Mix (2) when that name is free`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.playlistByName("Mix") } returns playlist(9L, "Mix")
        coEvery { importer.preview(any(), any()) } returns preview(name = "Mix", existingPlaylistId = 9L)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Mix.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()
        viewModel.onKeepBothClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) {
            importer.save(match { it.name == "Mix (2)" && it.existingPlaylistId == null }, ImportMode.NEW)
        }
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Imported(songCount = 2, playlistName = "Mix (2)"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `keep both picks the first free (n) after the names already taken`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.playlistByName("Mix") } returns playlist(9L, "Mix")
        coEvery { playlistRepository.playlistByName("Mix (2)") } returns playlist(10L, "Mix (2)")
        coEvery { playlistRepository.playlistByName("Mix (3)") } returns null
        coEvery { importer.preview(any(), any()) } returns preview(name = "Mix", existingPlaylistId = 9L)
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Mix.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()
        viewModel.onKeepBothClick()
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 1) {
            importer.save(match { it.name == "Mix (3)" && it.existingPlaylistId == null }, ImportMode.NEW)
        }
        coVerify(exactly = 0) { playlistRepository.playlistByName("Mix (4)") }
        coVerify(exactly = 0) { importer.save(any(), ImportMode.REPLACE) }
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Imported(songCount = 2, playlistName = "Mix (3)"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cancel on the conflict dialog returns to the preview and writes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.playlistByName("Road Trip") } returns playlist(9L, "Road Trip")
        val previewResult = preview(name = "Road Trip", existingPlaylistId = 9L)
        coEvery { importer.preview(any(), any()) } returns previewResult
        val viewModel = newViewModel()

        viewModel.onImportFilePicked("Road Trip.m3u") { ByteArray(0) }
        testScheduler.advanceUntilIdle()
        viewModel.onImportClick()
        testScheduler.advanceUntilIdle()
        viewModel.onConflictCancel()
        testScheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(M3uUiState.Preview(previewResult))
        coVerify(exactly = 0) { importer.save(any(), any()) }
        viewModel.messages.test { expectNoEvents() }
    }

    // --- export ---

    @Test
    fun `exporting an empty playlist emits playlist is empty and asks for no file`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.exportTracks(5L) } returns emptyList()
        val viewModel = newViewModel()

        viewModel.onExportClick(5L, "Mix")
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.PlaylistEmpty)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.exportRequests.test { expectNoEvents() }
        coVerify(exactly = 0) { exporter.export(any()) }
    }

    @Test
    fun `exporting asks for a file named after the playlist, with reserved characters replaced`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.exportTracks(5L) } returns threeTracks
        val viewModel = newViewModel()

        viewModel.onExportClick(5L, "AC/DC: Live")
        testScheduler.advanceUntilIdle()

        viewModel.exportRequests.test {
            assertThat(awaitItem()).isEqualTo("AC_DC_ Live.m3u")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `picking a destination writes the exported bytes and emits exported N songs`() = runTest(mainDispatcherRule.dispatcher) {
        val bytes = "#EXTM3U\n#EXTINF:-1,One\n/a.mp3\n".toByteArray()
        coEvery { playlistRepository.exportTracks(5L) } returns threeTracks
        coEvery { exporter.export(5L) } returns bytes
        val viewModel = newViewModel()
        var written: ByteArray? = null

        viewModel.onExportClick(5L, "Road Trip")
        testScheduler.advanceUntilIdle()
        viewModel.onExportDestinationPicked { written = it }
        testScheduler.advanceUntilIdle()

        assertThat(written?.toList()).isEqualTo(bytes.toList())
        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.Exported(songCount = 3))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a destination that cannot be written emits the save error`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.exportTracks(5L) } returns threeTracks
        coEvery { exporter.export(5L) } returns "#EXTM3U\n".toByteArray()
        val viewModel = newViewModel()

        viewModel.onExportClick(5L, "Road Trip")
        testScheduler.advanceUntilIdle()
        viewModel.onExportDestinationPicked { throw IOException("disk full") }
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.ExportFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an export that fails to build emits the save error and writes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { playlistRepository.exportTracks(5L) } returns threeTracks
        coEvery { exporter.export(5L) } throws IOException("resolve failed")
        val viewModel = newViewModel()
        var written: ByteArray? = null

        viewModel.onExportClick(5L, "Road Trip")
        testScheduler.advanceUntilIdle()
        viewModel.onExportDestinationPicked { written = it }
        testScheduler.advanceUntilIdle()

        viewModel.messages.test {
            assertThat(awaitItem()).isEqualTo(M3uMessage.ExportFailed)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(written).isNull()
    }
}
