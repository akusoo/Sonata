package com.fadhli.sonata.ui.detail

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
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
 * Covers [ArtistDetailViewModel]'s state management for artist details, their albums,
 * and their tracks, and playback actions (play all, shuffle, track clicks).
 */
class ArtistDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeArtist(id: Long, name: String): Artist {
        return Artist(
            id = id,
            name = name,
            trackCount = 5,
            albumCount = 2,
            representativeTrackId = 200 + id,
            representativeTrackUri = mockk<Uri>(),
            durationMs = 0L,
        )
    }

    private fun createFakeAlbum(id: Long, title: String, artistId: Long = 1L): Album {
        return Album(
            id = id,
            title = title,
            artist = "Artist $artistId",
            artistId = artistId,
            trackCount = 3,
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
        artistId: Long = 1L,
        albumId: Long = 1L,
    ): Track {
        return Track(
            id = id,
            title = title,
            artist = "Artist $artistId",
            artistId = artistId,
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
        val artistsFlow = MutableSharedFlow<List<Artist>>()
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns artistsFlow
            every { albums() } returns albumsFlow
            every { tracksForArtist(1L) } returns tracksFlow
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded when artists, albums, and tracks emit`() = runTest(mainDispatcherRule.dispatcher) {
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(
            createFakeAlbum(1, "Album 1", artistId = 1L),
            createFakeAlbum(2, "Album 2", artistId = 1L),
        )
        val tracks = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
            createFakeTrack(2, "Track 2", artistId = 1L, albumId = 2L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when artist is not in the emitted list`() = runTest(mainDispatcherRule.dispatcher) {
        val otherArtist = createFakeArtist(2, "Other Artist")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(otherArtist))
            every { albums() } returns flowOf(emptyList())
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when artists list is empty`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(emptyList())
            every { albums() } returns flowOf(emptyList())
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded contains only albums holding a track of the artist, keeping repository order`() =
        runTest(mainDispatcherRule.dispatcher) {
            val artist = createFakeArtist(1, "Test Artist")
            val allAlbums = listOf(
                createFakeAlbum(1, "Album 1", artistId = 1L),
                createFakeAlbum(2, "Album 2", artistId = 2L),
                createFakeAlbum(3, "Album 3", artistId = 1L),
            )
            val expectedAlbums = listOf(
                allAlbums[0],
                allAlbums[2],
            )
            // 3c-14: the strip is "albums holding one of the artist's tracks", not Album.artistId.
            val tracks = listOf(
                createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
                createFakeTrack(3, "Track 3", artistId = 1L, albumId = 3L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { artists() } returns flowOf(listOf(artist))
                every { albums() } returns flowOf(allAlbums)
                every { tracksForArtist(1L) } returns flowOf(tracks)
            }
            val viewModel = ArtistDetailViewModel(
                artistId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepo(),
                playbackController = mockk(relaxed = true),
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                awaitItem() // Loading
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(ArtistDetailUiState.Loaded::class.java)
                assertThat((loaded as ArtistDetailUiState.Loaded).albums).isEqualTo(expectedAlbums)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Loaded has empty albums list when none of the artist's tracks are on a listed album`() = runTest(mainDispatcherRule.dispatcher) {
        val artist = createFakeArtist(1, "Test Artist")
        val allAlbums = listOf(
            createFakeAlbum(1, "Album 1", artistId = 2L),
            createFakeAlbum(2, "Album 2", artistId = 2L),
        )
        val tracks = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 9L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(allAlbums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            val loaded = awaitItem()
            assertThat(loaded).isInstanceOf(ArtistDetailUiState.Loaded::class.java)
            assertThat((loaded as ArtistDetailUiState.Loaded).albums).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState updates on second emission from repository`() = runTest(mainDispatcherRule.dispatcher) {
        val initialArtist = createFakeArtist(1, "Artist")
        val updatedArtist = createFakeArtist(1, "Renamed Artist")
        val tracks1 = listOf(createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L))
        val tracks2 = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
            createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
        )
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(initialArtist), listOf(updatedArtist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks1, tracks2)
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loaded(initialArtist, albums, tracks1, favoriteTrackIds = emptySet()))
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loaded(updatedArtist, albums, tracks2, favoriteTrackIds = emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== onPlayAll ==========

    @Test
    fun `onPlayAll with Loaded state calls setShuffleModeEnabled(false) then playQueue`() =
        runTest(mainDispatcherRule.dispatcher) {
            val artist = createFakeArtist(1, "Test Artist")
            val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
            val tracks = listOf(
                createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
                createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { artists() } returns flowOf(listOf(artist))
                every { albums() } returns flowOf(albums)
                every { tracksForArtist(1L) } returns flowOf(tracks)
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = ArtistDetailViewModel(
                artistId = 1L,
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
        val artistsFlow = MutableSharedFlow<List<Artist>>()
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns artistsFlow
            every { albums() } returns albumsFlow
            every { tracksForArtist(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
            every { artists() } returns flowOf(emptyList())
            every { albums() } returns flowOf(emptyList())
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
            val artist = createFakeArtist(1, "Test Artist")
            val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
            val tracks = listOf(
                createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
                createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
                createFakeTrack(3, "Track 3", artistId = 1L, albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { artists() } returns flowOf(listOf(artist))
                every { albums() } returns flowOf(albums)
                every { tracksForArtist(1L) } returns flowOf(tracks)
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = ArtistDetailViewModel(
                artistId = 1L,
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
        val artistsFlow = MutableSharedFlow<List<Artist>>()
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns artistsFlow
            every { albums() } returns albumsFlow
            every { tracksForArtist(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
            every { artists() } returns flowOf(emptyList())
            every { albums() } returns flowOf(emptyList())
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val tracks = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
            createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
            createFakeTrack(3, "Track 3", artistId = 1L, albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val tracks = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
            createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val tracks = listOf(createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val tracks = listOf(
            createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
            createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
        val artistsFlow = MutableSharedFlow<List<Artist>>()
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns artistsFlow
            every { albums() } returns albumsFlow
            every { tracksForArtist(1L) } returns tracksFlow
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
            every { artists() } returns flowOf(emptyList())
            every { albums() } returns flowOf(emptyList())
            every { tracksForArtist(1L) } returns flowOf(emptyList())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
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
            val artist = createFakeArtist(1, "Test Artist")
            val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
            val tracks = listOf(
                createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
                createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
                createFakeTrack(3, "Track 3", artistId = 1L, albumId = 1L),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { artists() } returns flowOf(listOf(artist))
                every { albums() } returns flowOf(albums)
                every { tracksForArtist(1L) } returns flowOf(tracks)
            }
            val viewModel = ArtistDetailViewModel(
                artistId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepo(setOf(1L, 3L)),
                playbackController = mockk(relaxed = true),
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = setOf(1L, 3L)),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Loaded favoriteTrackIds is empty when no track is favorited`() = runTest(mainDispatcherRule.dispatcher) {
        val artist = createFakeArtist(1, "Test Artist")
        val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
        val tracks = listOf(createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(1L) } returns flowOf(tracks)
        }
        val viewModel = ArtistDetailViewModel(
            artistId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepo(emptySet()),
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Loaded favoriteTrackIds updates when a favorite is toggled while collecting`() =
        runTest(mainDispatcherRule.dispatcher) {
            val artist = createFakeArtist(1, "Test Artist")
            val albums = listOf(createFakeAlbum(1, "Album 1", artistId = 1L))
            val tracks = listOf(
                createFakeTrack(1, "Track 1", artistId = 1L, albumId = 1L),
                createFakeTrack(2, "Track 2", artistId = 1L, albumId = 1L),
            )
            // Stands in for the DAO's live favorited-ID set: a toggle re-emits the new set.
            val favoriteIds = MutableStateFlow<Set<Long>>(emptySet())
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { artists() } returns flowOf(listOf(artist))
                every { albums() } returns flowOf(albums)
                every { tracksForArtist(1L) } returns flowOf(tracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns favoriteIds
            }
            val viewModel = ArtistDetailViewModel(
                artistId = 1L,
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                derivationDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(ArtistDetailUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = emptySet()),
                )

                favoriteIds.value = setOf(2L)
                assertThat(awaitItem()).isEqualTo(
                    ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = setOf(2L)),
                )

                favoriteIds.value = emptySet()
                assertThat(awaitItem()).isEqualTo(
                    ArtistDetailUiState.Loaded(artist, albums, tracks, favoriteTrackIds = emptySet()),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }
}
