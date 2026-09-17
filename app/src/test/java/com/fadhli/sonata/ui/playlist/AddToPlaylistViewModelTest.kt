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
