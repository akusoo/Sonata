package com.fadhli.sonata.ui.playlist

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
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
            playbackController = mockk(relaxed = true),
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
            playbackController = mockk(relaxed = true),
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
            playbackController = mockk(relaxed = true),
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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks, totalDurationMs = tracks.sumOf { it.durationMs }))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loading becomes NotFound when the first emission has no matching playlist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(2L), playlist(3L)))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks, totalDurationMs = tracks.sumOf { it.durationMs }))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", tracks, totalDurationMs = tracks.sumOf { it.durationMs }))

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
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Mix", emptyList()))

            playlists.value = listOf(playlist(1L, "Renamed"))

            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loaded("Renamed", emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== isPinned field tests ==========

    @Test
    fun `Loaded_isPinned_isTrueWhenPlaylistIsPinned`() = runTest(mainDispatcherRule.dispatcher) {
        val pinnedPlaylist = PlaylistEntity(id = 1L, name = "Pinned", createdAt = 1000L, pinnedAt = 1500L)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(pinnedPlaylist))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            val loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).isPinned).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded_isPinned_isFalseWhenPlaylistIsNotPinned`() = runTest(mainDispatcherRule.dispatcher) {
        val unpinnedPlaylist = PlaylistEntity(id = 1L, name = "Unpinned", createdAt = 1000L, pinnedAt = null)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(unpinnedPlaylist))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            val loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).isPinned).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== totalDurationMs field tests ==========

    @Test
    fun `Loaded_totalDurationMs_equalsSumOfTrackDurations`() = runTest(mainDispatcherRule.dispatcher) {
        val t1 = track(1L).copy(durationMs = 100_000)
        val t2 = track(2L).copy(durationMs = 150_000)
        val t3 = track(3L).copy(durationMs = 200_000)
        val tracks = listOf(t1, t2, t3)
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            val loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).totalDurationMs).isEqualTo(450_000L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded_totalDurationMs_isZeroForEmptyPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            val loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).totalDurationMs).isEqualTo(0L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded_isPinned_updatesWhenPlaylistPinStateChanges`() = runTest(mainDispatcherRule.dispatcher) {
        val playlists = MutableStateFlow(listOf(PlaylistEntity(id = 1L, name = "Mix", createdAt = 1000L, pinnedAt = null)))
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns playlists
            every { playlistTracks(1L) } returns MutableStateFlow(emptyList())
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            var loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).isPinned).isFalse()

            playlists.value = listOf(PlaylistEntity(id = 1L, name = "Mix", createdAt = 1000L, pinnedAt = 2000L))

            loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).isPinned).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded_totalDurationMs_updatesWhenTracksChange`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = MutableStateFlow(listOf(track(1L).copy(durationMs = 100_000)))
        val repository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns tracks
        }
        val viewModel = PlaylistDetailViewModel(playlistId = 1L, playlistRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            var loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).totalDurationMs).isEqualTo(100_000L)

            tracks.value = listOf(
                track(1L).copy(durationMs = 100_000),
                track(2L).copy(durationMs = 150_000),
            )

            loaded = awaitItem()
            assert(loaded is PlaylistDetailUiState.Loaded)
            assertThat((loaded as PlaylistDetailUiState.Loaded).totalDurationMs).isEqualTo(250_000L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== onRemove tests ==========

    @Test
    fun `onRemove_callsRepositoryRemoveTrackFromPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        every { playlistRepository.playlists() } returns flowOf()
        every { playlistRepository.playlistTracks(any()) } returns flowOf()

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = mockk(relaxed = true),
        )

        viewModel.onRemove(42L)
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.removeTrackFromPlaylist(1L, 42L) }
    }

    // ========== onUnpin tests ==========

    @Test
    fun `onUnpin_callsRepositoryUnpinPlaylist`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository: PlaylistRepository = mockk(relaxed = true)
        every { playlistRepository.playlists() } returns flowOf()
        every { playlistRepository.playlistTracks(any()) } returns flowOf()

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = mockk(relaxed = true),
        )

        viewModel.onUnpin()
        testScheduler.advanceUntilIdle()

        coVerify { playlistRepository.unpinPlaylist(1L) }
    }

    // ========== onPlayAll tests ==========

    @Test
    fun `onPlayAll_withLoadedStateAndTracks_callsSetShuffleThenPlayQueue`() = runTest(mainDispatcherRule.dispatcher) {
        val t1 = track(1L)
        val t2 = track(2L)
        val tracks = listOf(t1, t2)
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded

            viewModel.onPlayAll()

            verifyOrder {
                playbackController.setShuffleModeEnabled(false)
                playbackController.playQueue(tracks, 0)
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPlayAll_whenLoading_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns MutableSharedFlow()
            every { playlistTracks(any()) } returns MutableSharedFlow()
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)

            viewModel.onPlayAll()
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPlayAll_whenNotFound_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(emptyList())
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.NotFound)

            viewModel.onPlayAll()
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onPlayAll_withEmptyTracks_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded with empty tracks

            viewModel.onPlayAll()
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== onShuffle tests ==========

    @Test
    fun `onShuffle_withLoadedStateAndTracks_callsPlayQueueShuffled`() = runTest(mainDispatcherRule.dispatcher) {
        val t1 = track(1L)
        val t2 = track(2L)
        val tracks = listOf(t1, t2)
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded

            viewModel.onShuffle()

            io.mockk.verify(exactly = 1) { playbackController.playQueueShuffled(tracks) }
            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onShuffle_whenLoading_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository = mockk<PlaylistRepository>(relaxed = true) {
            every { playlists() } returns MutableSharedFlow()
            every { playlistTracks(any()) } returns MutableSharedFlow()
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)

            viewModel.onShuffle()
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onShuffle_withEmptyTracks_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded with empty tracks

            viewModel.onShuffle()
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== onTrackClick tests ==========

    @Test
    fun `onTrackClick_withLoadedStateAndValidIndex_callsPlayQueueAtIndex`() = runTest(mainDispatcherRule.dispatcher) {
        val t1 = track(1L)
        val t2 = track(2L)
        val tracks = listOf(t1, t2)
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded

            viewModel.onTrackClick(1)

            io.mockk.verify(exactly = 1) { playbackController.playQueue(tracks, 1, true) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onTrackClick_withNegativeIndex_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(1L), track(2L))
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded

            viewModel.onTrackClick(-1)
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onTrackClick_withOutOfRangeIndex_doesNothing`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(track(1L), track(2L))
        val playlistRepository = mockk<PlaylistRepository> {
            every { playlists() } returns flowOf(listOf(playlist(1L)))
            every { playlistTracks(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)

        val viewModel = PlaylistDetailViewModel(
            playlistId = 1L,
            playlistRepository = playlistRepository,
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(PlaylistDetailUiState.Loading)
            awaitItem() // Loaded

            viewModel.onTrackClick(10)
            testScheduler.advanceUntilIdle()

            io.mockk.verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
