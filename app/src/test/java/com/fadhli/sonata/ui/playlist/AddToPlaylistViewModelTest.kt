package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.playlist.PlaylistRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class AddToPlaylistViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun uiState_carriesTheTrackCountPerPlaylist() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        val playlists = listOf(
            PlaylistEntity(id = 1, name = "Playlist 1", createdAt = 0),
            PlaylistEntity(id = 2, name = "Playlist 2", createdAt = 0),
        )
        io.mockk.every { playlistRepository.playlists() } returns flowOf(playlists)
        io.mockk.every { playlistRepository.playlistTrackCounts() } returns flowOf(mapOf(1L to 7))
        coEvery { playlistRepository.playlistIdsContaining(1L) } returns emptySet()

        val viewModel = AddToPlaylistViewModel(trackId = 1L, playlistRepository = playlistRepository)

        app.cash.turbine.turbineScope {
            val turbine = viewModel.uiState.testIn(backgroundScope)
            var state = turbine.awaitItem()
            while (state !is AddToPlaylistUiState.Loaded) state = turbine.awaitItem()
            com.google.common.truth.Truth.assertThat(state.trackCounts).containsExactly(1L, 7)
            turbine.cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onToggle_addsTrackWhenNotPresent() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        val playlists = listOf(
            PlaylistEntity(id = 1, name = "Playlist 1", createdAt = 0),
        )

        io.mockk.every { playlistRepository.playlists() } returns flowOf(playlists)
        coEvery { playlistRepository.playlistIdsContaining(1L) } returns emptySet()

        val viewModel = AddToPlaylistViewModel(
            trackId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.onToggle(1L, "Playlist 1")
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.addTrackToPlaylist(1L, 1L) }
    }

    @Test
    fun onCreateAndAdd_createsPlaylistAndAddsTrack() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        val playlists = emptyList<PlaylistEntity>()

        io.mockk.every { playlistRepository.playlists() } returns flowOf(playlists)
        coEvery { playlistRepository.playlistIdsContaining(1L) } returns emptySet()
        coEvery { playlistRepository.createPlaylist("New Playlist") } returns 10L

        val viewModel = AddToPlaylistViewModel(
            trackId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.onCreateAndAdd("New Playlist")
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.createPlaylist("New Playlist") }
        coVerify { playlistRepository.addTrackToPlaylist(10L, 1L) }
    }

    @Test
    fun onCreateAndAdd_ignoresBlankName() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        val playlists = emptyList<PlaylistEntity>()

        io.mockk.every { playlistRepository.playlists() } returns flowOf(playlists)
        coEvery { playlistRepository.playlistIdsContaining(1L) } returns emptySet()

        val viewModel = AddToPlaylistViewModel(
            trackId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.onCreateAndAdd("")

        coVerify(exactly = 0) { playlistRepository.createPlaylist(any()) }
    }

    @Test
    fun onCreateAndAdd_ignoresWhitespaceOnlyName() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        val playlists = emptyList<PlaylistEntity>()

        io.mockk.every { playlistRepository.playlists() } returns flowOf(playlists)
        coEvery { playlistRepository.playlistIdsContaining(1L) } returns emptySet()

        val viewModel = AddToPlaylistViewModel(
            trackId = 1L,
            playlistRepository = playlistRepository,
        )

        viewModel.onCreateAndAdd("   ")

        coVerify(exactly = 0) { playlistRepository.createPlaylist(any()) }
    }
}
