package com.fadhli.sonata.ui.playlist

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class PlaylistDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun playlist(id: Long, name: String = "Playlist $id") =
        PlaylistEntity(id = id, name = name, createdAt = 1000L * id)

    private fun track(id: Long) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
        artistId = 10 + id,
        album = "Album $id",
        albumId = 100 + id,
        durationMs = 180_000,
        trackNumber = id.toInt(),
        dateAddedSeconds = 1_234_567_890 + id,
        contentUri = mockk<Uri>(),
        albumArtUri = mockk<Uri>(),
    )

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

    // ========== Loading / Loaded / NotFound transitions ==========

    @Test
    fun `stays Loading while the playlists flow has not emitted`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns MutableSharedFlow()
            every { playlistTracks(1L) } returns MutableStateFlow(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `stays Loading while the tracks flow has not emitted`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns MutableStateFlow(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns MutableSharedFlow()
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `Loading becomes Loaded when the playlist is in the emitted list`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(7L), track(8L))
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L, "Mix"), playlist(2L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loading becomes NotFound when the first emission has no matching playlist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(2L), playlist(3L)))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty playlists list is NotFound, not Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(emptyList())
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loading then Loaded then NotFound when the playlist is deleted`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(7L))
        val playlists = MutableStateFlow(listOf(playlist(1L, "Mix"), playlist(2L)))
        val playlistTracks = MutableStateFlow(tracks)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns playlists
            every { playlistTracks(1L) } returns playlistTracks
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks))

            // Delete: the playlist row goes, and its membership cascades away.
            playlists.value = listOf(playlist(2L))
            playlistTracks.value = emptyList()

            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `NotFound still arrives when the tracks flow empties before the playlists flow`() = runTest(mainDispatcherRule.dispatcher) {
        // Room re-emits the two flows independently, so on a delete the
        // cascaded (now empty) tracks can arrive first: the screen then sees
        // Loaded with no tracks for a beat before NotFound. Pins that order
        // and that it still ends in NotFound.
        val tracks = listOf(track(7L))
        val playlists = MutableStateFlow(listOf(playlist(1L, "Mix")))
        val playlistTracks = MutableStateFlow(tracks)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns playlists
            every { playlistTracks(1L) } returns playlistTracks
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks))

            playlistTracks.value = emptyList()
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", emptyList()))

            playlists.value = emptyList()
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `renaming the playlist stays Loaded with the new name`() = runTest(mainDispatcherRule.dispatcher) {
        val playlists = MutableStateFlow(listOf(playlist(1L, "Mix")))
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns playlists
            every { playlistTracks(1L) } returns MutableStateFlow(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", emptyList()))

            playlists.value = listOf(playlist(1L, "Renamed"))

            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Renamed", emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
