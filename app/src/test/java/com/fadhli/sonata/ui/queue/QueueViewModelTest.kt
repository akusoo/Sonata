package com.fadhli.sonata.ui.queue

import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * [QueueViewModel.onHistoryItemClick] resolves the tapped [QueueItem] to a full
 * [Track] from the library (history only holds queue items) and replays it.
 */
class QueueViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val controller = mockk<PlaybackController>(relaxed = true) {
        every { state } returns MutableStateFlow(PlaybackUiState.DISCONNECTED)
    }
    private val inLibrary = mockk<Track>(relaxed = true) { every { id } returns 7L }
    private val other = mockk<Track>(relaxed = true) { every { id } returns 8L }
    private val library = mockk<MediaLibraryRepository> {
        every { allTracks() } returns flowOf(listOf(other, inLibrary))
    }

    private lateinit var viewModel: QueueViewModel

    @Before
    fun setUp() {
        viewModel = QueueViewModel(controller, library)
    }

    private fun item(trackId: Long) =
        QueueItem(trackId = trackId, title = "t", artist = "a", album = "al", artworkUri = null)

    @Test
    fun `history tap replays the matching library track`() = runTest {
        viewModel.onHistoryItemClick(item(7L))
        advanceUntilIdle()
        verify(exactly = 1) { controller.replayTrack(inLibrary) }
    }

    @Test
    fun `history tap on a track no longer in the library is a no-op`() = runTest {
        viewModel.onHistoryItemClick(item(99L))
        advanceUntilIdle()
        verify(exactly = 0) { controller.replayTrack(any()) }
    }
}
