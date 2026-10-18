package com.fadhli.sonata.ui.detail

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [AlbumDetailViewModel]'s state management for album details and tracks,
 * and playback actions (play all, shuffle, track clicks).
 */
class AlbumDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeAlbum(id: Long, title: String): Album {
        return Album(
            id = id,
            title = title,
            artist = "Artist $id",
            artistId = 10 + id,
            trackCount = 5,
            albumArtUri = mockk<Uri>(),
            representativeTrackId = 100 + id,
            representativeTrackUri = mockk<Uri>(),
            durationMs = 0L,
            year = null,
        )
    }

    private fun createFakeTrack(
        id: Long,
        title: String,
        albumId: Long = 1L,
    ): Track {
        return Track(
            id = id,
            title = title,
            artist = "Artist $id",
            artistId = 10 + id,
            album = "Album $albumId",
            albumId = albumId,
            durationMs = 180000,
            trackNumber = id.toInt(),
            dateAddedSeconds = 1234567890 + id * 10,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    /**
     * Stands in for [FavoriteRepository] at the repository boundary: its favorited-ID flow emits
     * [ids] (what the Room DAO would report), so the VM only ever sees the repository's Flow.
     */
    private fun favoriteRepo(ids: Set<Long> = emptySet()): FavoriteRepository =
        mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(ids)
        }

    // ========== State transitions ==========

    @Test
    fun `uiState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns albumsFlow
            every { tracksForAlbum(1L) } returns tracksFlow
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded when albums and tracks emit`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(
            createFakeTrack(1, "Track 1", albumId = 1L),
            createFakeTrack(2, "Track 2", albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when album is not in the emitted list`() = runTest(mainDispatcherRule.dispatcher) {
        val otherAlbum = createFakeAlbum(2, "Other Album")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(otherAlbum))
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when albums list is empty`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(emptyList())
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState updates on second emission from repository`() = runTest(mainDispatcherRule.dispatcher) {
        val initialAlbum = createFakeAlbum(1, "Album")
        val updatedAlbum = createFakeAlbum(1, "Renamed Album")
        val tracks1 = listOf(createFakeTrack(1, "Track 1", albumId = 1L))
        val tracks2 = listOf(
            createFakeTrack(1, "Track 1", albumId = 1L),
            createFakeTrack(2, "Track 2", albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(initialAlbum), listOf(updatedAlbum))
            every { tracksForAlbum(1L) } returns flowOf(tracks1, tracks2)
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loaded(initialAlbum, tracks1, favoriteTrackIds = emptySet()))
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loaded(updatedAlbum, tracks2, favoriteTrackIds = emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== onPlayAll ==========

    @Test
    fun `onPlayAll with Loaded state calls setShuffleModeEnabled(false) then playQueue`() =
        runTest(mainDispatcherRule.dispatcher) {
            val album = createFakeAlbum(1, "Test Album")
            val tracks = listOf(
                createFakeTrack(1, "Track 1", albumId = 1L),
                createFakeTrack(2, "Track 2", albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(album))
                every { tracksForAlbum(1L) } returns flowOf(tracks)
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = AlbumDetailViewModel(
                albumId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepo(),
                playbackController = playbackController,
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                awaitItem() // Loading
                awaitItem() // Loaded
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.onPlayAll()

            verifyOrder {
                playbackController.setShuffleModeEnabled(false)
                playbackController.playQueue(tracks, 0)
            }
        }

    @Test
    fun `onPlayAll with Loading state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns albumsFlow
            every { tracksForAlbum(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayAll()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onPlayAll with NotFound state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(emptyList())
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // NotFound
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayAll()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onPlayAll with empty tracks list does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded with empty tracks
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayAll()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    // ========== onShuffle ==========

    @Test
    fun `onShuffle with Loaded state starts a shuffled queue from the first item in shuffle order`() =
        runTest(mainDispatcherRule.dispatcher) {
            val album = createFakeAlbum(1, "Test Album")
            val tracks = listOf(
                createFakeTrack(1, "Track 1", albumId = 1L),
                createFakeTrack(2, "Track 2", albumId = 1L),
                createFakeTrack(3, "Track 3", albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(album))
                every { tracksForAlbum(1L) } returns flowOf(tracks)
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = AlbumDetailViewModel(
                albumId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepo(),
                playbackController = playbackController,
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                awaitItem() // Loading
                awaitItem() // Loaded
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.onShuffle()

            verify(exactly = 1) { playbackController.playQueueShuffled(tracks) }
            // Never an explicit start index: with shuffle on that would skip the slots before it.
            verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
        }

    @Test
    fun `onShuffle with Loading state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns albumsFlow
            every { tracksForAlbum(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onShuffle()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
        verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
    }

    @Test
    fun `onShuffle with NotFound state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(emptyList())
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // NotFound
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onShuffle()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
        verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
    }

    @Test
    fun `onShuffle with empty tracks list does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded with empty tracks
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onShuffle()

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
        verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
    }

    // ========== onTrackClick ==========

    @Test
    fun `onTrackClick with valid index calls playQueue with that index`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(
            createFakeTrack(1, "Track 1", albumId = 1L),
            createFakeTrack(2, "Track 2", albumId = 1L),
            createFakeTrack(3, "Track 3", albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(1)

        verify(exactly = 1) { playbackController.playQueue(tracks, 1, true) }
    }

    @Test
    fun `onTrackClick with index 0 calls playQueue with that index`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(
            createFakeTrack(1, "Track 1", albumId = 1L),
            createFakeTrack(2, "Track 2", albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(0)

        verify(exactly = 1) { playbackController.playQueue(tracks, 0, true) }
    }

    @Test
    fun `onTrackClick with negative index does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(createFakeTrack(1, "Track 1", albumId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(-1)

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onTrackClick with index out of bounds does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(
            createFakeTrack(1, "Track 1", albumId = 1L),
            createFakeTrack(2, "Track 2", albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(2)

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onTrackClick with Loading state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns albumsFlow
            every { tracksForAlbum(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(0)

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onTrackClick with NotFound state does nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(emptyList())
            every { tracksForAlbum(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // NotFound
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onTrackClick(0)

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    // ========== favoriteTrackIds ==========

    @Test
    fun `Loaded favoriteTrackIds reflects the favorited track ids from the repository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val album = createFakeAlbum(1, "Test Album")
            val tracks = listOf(
                createFakeTrack(1, "Track 1", albumId = 1L),
                createFakeTrack(2, "Track 2", albumId = 1L),
                createFakeTrack(3, "Track 3", albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(album))
                every { tracksForAlbum(1L) } returns flowOf(tracks)
            }
            val viewModel = AlbumDetailViewModel(
                albumId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepo(setOf(1L, 3L)),
                playbackController = mockk(relaxed = true),
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = setOf(1L, 3L)),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Loaded favoriteTrackIds is empty when no track is favorited`() = runTest(mainDispatcherRule.dispatcher) {
        val album = createFakeAlbum(1, "Test Album")
        val tracks = listOf(createFakeTrack(1, "Track 1", albumId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(tracks)
        }
        val viewModel = AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(emptySet()),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded favoriteTrackIds updates when a favorite is toggled while collecting`() =
        runTest(mainDispatcherRule.dispatcher) {
            val album = createFakeAlbum(1, "Test Album")
            val tracks = listOf(
                createFakeTrack(1, "Track 1", albumId = 1L),
                createFakeTrack(2, "Track 2", albumId = 1L),
            )
            // Stands in for the DAO's live favorited-ID set: a toggle re-emits the new set.
            val favoriteIds = MutableStateFlow<Set<Long>>(emptySet())
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(album))
                every { tracksForAlbum(1L) } returns flowOf(tracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns favoriteIds
            }
            val viewModel = AlbumDetailViewModel(
                albumId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(AlbumDetailUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()),
                )

                favoriteIds.value = setOf(2L)
                assertThat(awaitItem()).isEqualTo(
                    AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = setOf(2L)),
                )

                favoriteIds.value = emptySet()
                assertThat(awaitItem()).isEqualTo(
                    AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }
}
