package com.fadhli.sonata.ui.playlist

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class PlaylistDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun uiState_emitsLoadingInitially() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        io.mockk.every { playlistRepository.playlists() } returns flowOf()
        io.mockk.every { playlistRepository.playlistTracks(any()) } returns flowOf()

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assert(initial is PlaylistDetailUiState.Loading)
        }
    }

    @Test
    fun onReorder_callsRepositoryReorderTrack() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        io.mockk.every { playlistRepository.playlists() } returns flowOf()
        io.mockk.every { playlistRepository.playlistTracks(any()) } returns flowOf()

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.onReorder(0, 1)
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.reorderTrack(1L, 0, 1) }
    }

    @Test
    fun onReorder_passesCorrectIndices() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        io.mockk.every { playlistRepository.playlists() } returns flowOf()
        io.mockk.every { playlistRepository.playlistTracks(any()) } returns flowOf()

        val viewModel = PlaylistDetailViewModel(
            playlistId = 2L,
            playlistRepository = playlistRepository,
        )

        viewModel.onReorder(5, 3)
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.reorderTrack(2L, 5, 3) }
    }
}
