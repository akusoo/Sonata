package com.fadhli.sonata.ui.playlist

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import android.net.Uri
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import io.mockk.verify
import io.mockk.verifyOrder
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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onRenamePlaylist(1L, "")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.renamePlaylist(any(), any()) }
    }

    @Test
    fun `onRenamePlaylist with whitespace-only name does not call repository renamePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onRenamePlaylist(1L, "  \t  ")

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.renamePlaylist(any(), any()) }
    }

    @Test
    fun `onRenamePlaylist with valid name calls repository renamePlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onDeletePlaylist(1L)

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.deletePlaylist(1L) }
    }

    // --- pinned playlists ---

    @Test
    fun `Loaded pinned is empty when nothing is pinned`() = runTest(mainDispatcherRule.dispatcher) {
        val playlists = listOf(
            PlaylistEntity(id = 1L, name = "A", createdAt = 1000L),
            PlaylistEntity(id = 2L, name = "B", createdAt = 2000L),
        )
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(playlists)
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            val loaded = awaitItem() as PlaylistsUiState.Loaded
            assertThat(loaded.pinned).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded pinned lists only pinned playlists, most recently pinned first`() = runTest(mainDispatcherRule.dispatcher) {
        val unpinned = PlaylistEntity(id = 1L, name = "Unpinned", createdAt = 1000L)
        val pinnedFirst = PlaylistEntity(id = 2L, name = "Pinned first", createdAt = 2000L, pinnedAt = 5000L)
        val pinnedLast = PlaylistEntity(id = 3L, name = "Pinned last", createdAt = 3000L, pinnedAt = 9000L)
        val pinnedMiddle = PlaylistEntity(id = 4L, name = "Pinned middle", createdAt = 500L, pinnedAt = 7000L)
        val all = listOf(pinnedLast, unpinned, pinnedFirst, pinnedMiddle)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(all)
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            val loaded = awaitItem() as PlaylistsUiState.Loaded
            assertThat(loaded.pinned).containsExactly(pinnedLast, pinnedMiddle, pinnedFirst).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded playlists still contains pinned playlists in the repository's order`() = runTest(mainDispatcherRule.dispatcher) {
        val unpinned = PlaylistEntity(id = 1L, name = "Unpinned", createdAt = 3000L)
        val pinned = PlaylistEntity(id = 2L, name = "Pinned", createdAt = 2000L, pinnedAt = 8000L)
        val all = listOf(unpinned, pinned)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(all)
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            val loaded = awaitItem() as PlaylistsUiState.Loaded
            assertThat(loaded.playlists).containsExactly(unpinned, pinned).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded pinned keeps the incoming order for playlists pinned at the same instant`() = runTest(mainDispatcherRule.dispatcher) {
        val first = PlaylistEntity(id = 1L, name = "First", createdAt = 3000L, pinnedAt = 8000L)
        val second = PlaylistEntity(id = 2L, name = "Second", createdAt = 2000L, pinnedAt = 8000L)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(first, second))
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            val loaded = awaitItem() as PlaylistsUiState.Loaded
            assertThat(loaded.pinned).containsExactly(first, second).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `pinned follows repository re-emissions - renamed pin stays, unpinned and deleted playlists drop out`() = runTest(mainDispatcherRule.dispatcher) {
        val pinnedAt = 8000L
        val original = PlaylistEntity(id = 1L, name = "Old", createdAt = 1000L, pinnedAt = pinnedAt)
        val renamed = original.copy(name = "New")
        val unpinned = renamed.copy(pinnedAt = null)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(original), listOf(renamed), listOf(unpinned), emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistsUiState.Loading)
            assertThat((awaitItem() as PlaylistsUiState.Loaded).pinned).containsExactly(original)
            assertThat((awaitItem() as PlaylistsUiState.Loaded).pinned).containsExactly(renamed)
            assertThat((awaitItem() as PlaylistsUiState.Loaded).pinned).isEmpty()
            assertThat((awaitItem() as PlaylistsUiState.Loaded).pinned).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- onPinClick / onUnpinClick ---

    @Test
    fun `onPinClick calls repository pinPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onPinClick(7L)

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.pinPlaylist(7L) }
        coVerify(exactly = 0) { repository.unpinPlaylist(any()) }
    }

    @Test
    fun `onUnpinClick calls repository unpinPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
        }
        val viewModel = PlaylistsViewModel(playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onUnpinClick(7L)

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.unpinPlaylist(7L) }
        coVerify(exactly = 0) { repository.pinPlaylist(any()) }
    }

    // ---- overflow sheet: play / shuffle

    private fun track(id: Long) = Track(
        id = id,
        title = "T$id",
        artist = "A",
        artistId = 1L,
        album = "Al",
        albumId = 1L,
        durationMs = 1_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )

    @Test
    fun `onPlay turns shuffle off then queues the playlist from the first track`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(1), track(2), track(3))
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
            every { playlistTracks(5L) } returns flowOf(tracks)
        }
        val controller = mockk<PlaybackController>(relaxed = true)
        val viewModel = PlaylistsViewModel(repository, controller)

        viewModel.onPlay(5L)

        testScheduler.advanceUntilIdle()
        verifyOrder {
            controller.setShuffleModeEnabled(false)
            controller.playQueue(tracks, 0)
        }
    }

    @Test
    fun `onShuffle plays the whole playlist shuffled`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(1), track(2))
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
            every { playlistTracks(5L) } returns flowOf(tracks)
        }
        val controller = mockk<PlaybackController>(relaxed = true)
        val viewModel = PlaylistsViewModel(repository, controller)

        viewModel.onShuffle(5L)

        testScheduler.advanceUntilIdle()
        verify(exactly = 1) { controller.playQueueShuffled(tracks) }
    }

    @Test
    fun `onPlay and onShuffle of an empty playlist do nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns flowOf(emptyList())
            every { playlistTracks(5L) } returns flowOf(emptyList())
        }
        val controller = mockk<PlaybackController>(relaxed = true)
        val viewModel = PlaylistsViewModel(repository, controller)

        viewModel.onPlay(5L)
        viewModel.onShuffle(5L)

        testScheduler.advanceUntilIdle()
        verify(exactly = 0) { controller.playQueue(any(), any(), any()) }
        verify(exactly = 0) { controller.playQueueShuffled(any()) }
        verify(exactly = 0) { controller.setShuffleModeEnabled(any()) }
    }
}
