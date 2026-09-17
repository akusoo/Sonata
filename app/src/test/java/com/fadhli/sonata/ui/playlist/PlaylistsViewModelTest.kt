package com.fadhli.sonata.ui.playlist

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [PlaylistsViewModel]'s state management: initial loading state,
 * transition to loaded state, and the blank-name validation logic that
 * guards [onCreatePlaylist] and [onRenamePlaylist] from calling the
 * repository with empty/whitespace-only names.
 */
class PlaylistsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial uiState is Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with empty list when repository emits empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loaded(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with playlists when repository emits playlists`() = runTest(mainDispatcherRule.dispatcher) {
        val fakePlaylists = listOf(
            PlaylistEntity(id = 1L, name = "Playlist 1", createdAt = 1000L),
            PlaylistEntity(id = 2L, name = "Playlist 2", createdAt = 2000L),
        )
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(fakePlaylists)
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loaded(fakePlaylists))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits updated list when repository emits new playlists`() = runTest(mainDispatcherRule.dispatcher) {
        val initialPlaylists = listOf(
            PlaylistEntity(id = 1L, name = "Playlist 1", createdAt = 1000L),
        )
        val updatedPlaylists = initialPlaylists + PlaylistEntity(id = 2L, name = "Playlist 2", createdAt = 2000L)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(initialPlaylists, updatedPlaylists)
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loaded(initialPlaylists))
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loaded(updatedPlaylists))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- onCreatePlaylist blank-name guard ---

    @Test
    fun `onCreatePlaylist with blank name does not call repository createPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onCreatePlaylist("")

        // Give the coroutine time to potentially launch
        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.createPlaylist(any()) }
    }

    @Test
    fun `onCreatePlaylist with whitespace-only name does not call repository createPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onCreatePlaylist("   ")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.createPlaylist(any()) }
    }

    @Test
    fun `onCreatePlaylist with valid name calls repository createPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
            coEvery { createPlaylist("My Playlist") } returns 1L
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onCreatePlaylist("My Playlist")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.createPlaylist("My Playlist") }
    }

    // --- onRenamePlaylist blank-name guard ---

    @Test
    fun `onRenamePlaylist with blank name does not call repository renamePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onRenamePlaylist(1L, "")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.renamePlaylist(any(), any()) }
    }

    @Test
    fun `onRenamePlaylist with whitespace-only name does not call repository renamePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onRenamePlaylist(1L, "  \t  ")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.renamePlaylist(any(), any()) }
    }

    @Test
    fun `onRenamePlaylist with valid name calls repository renamePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onRenamePlaylist(1L, "New Name")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.renamePlaylist(1L, "New Name") }
    }

    // --- onDeletePlaylist ---

    @Test
    fun `onDeletePlaylist calls repository deletePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository)

        viewModel.onDeletePlaylist(1L)

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.deletePlaylist(1L) }
    }
}
