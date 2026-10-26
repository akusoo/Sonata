package com.fadhli.sonata.ui.detail

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [GenreDetailViewModel]: the Loading, Loaded and NotFound states, the favorites that come with
 * the tracks, and the play all / shuffle / row-tap actions (the same [DetailPlayback] as artist detail).
 */
class GenreDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeGenre(id: Long, name: String?): Genre = Genre(
        id = id,
        name = name,
        trackCount = 2,
        representativeTrackId = 1L,
        representativeTrackUri = mockk<Uri>(),
        durationMs = 360_000L,
    )

    private fun createFakeTrack(id: Long, title: String): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 1L,
        durationMs = 180_000,
        trackNumber = id.toInt(),
        dateAddedSeconds = 1_234_567_890 + id,
        contentUri = mockk<Uri>(),
        albumArtUri = mockk<Uri>(),
        genre = "Rock",
    )

    private fun favoriteRepo(ids: Set<Long> = emptySet()): FavoriteRepository =
        mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(ids)
        }

    private fun viewModel(
        genreId: Long,
        genres: kotlinx.coroutines.flow.Flow<List<Genre>>,
        tracks: kotlinx.coroutines.flow.Flow<List<Track>>,
        favoriteIds: Set<Long> = emptySet(),
        playbackController: PlaybackController = mockk(relaxed = true),
    ): GenreDetailViewModel {
        val repository = mockk<MediaLibraryRepository> {
            every { genres() } returns genres
            every { tracksForGenre(genreId) } returns tracks
        }
        return GenreDetailViewModel(
            genreId = genreId,
            mediaLibraryRepository = repository,
            favoriteRepository = favoriteRepo(favoriteIds),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    // ========== State transitions ==========

    @Test
    fun `uiState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val genresFlow = MutableSharedFlow<List<Genre>>()
        val tracksFlow = MutableSharedFlow<List<Track>>()
        val viewModel = viewModel(genreId = 5L, genres = genresFlow, tracks = tracksFlow)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(GenreDetailUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with the genre, its tracks and favorites`() = runTest(mainDispatcherRule.dispatcher) {
        val genre = createFakeGenre(5L, "Rock")
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
        val viewModel = viewModel(
            genreId = 5L,
            genres = flowOf(listOf(createFakeGenre(4L, "Jazz"), genre)),
            tracks = flowOf(tracks),
            favoriteIds = setOf(2L),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(GenreDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                GenreDetailUiState.Loaded(genre = genre, tracks = tracks, favoriteTrackIds = setOf(2L)),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the No genre entry loads by its id like any other genre`() = runTest(mainDispatcherRule.dispatcher) {
        val noGenre = createFakeGenre(0L, null)
        val tracks = listOf(createFakeTrack(7, "Untagged"))
        val viewModel = viewModel(genreId = 0L, genres = flowOf(listOf(createFakeGenre(5L, "Rock"), noGenre)), tracks = flowOf(tracks))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                GenreDetailUiState.Loaded(genre = noGenre, tracks = tracks, favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when the genre id is not in the library`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            genreId = 99L,
            genres = flowOf(listOf(createFakeGenre(5L, "Rock"))),
            tracks = flowOf(emptyList()),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(GenreDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when the genres list is empty`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(genreId = 5L, genres = flowOf(emptyList()), tracks = flowOf(emptyList()))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(GenreDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Playback actions ==========

    @Test
    fun `onPlayAll with Loaded state turns shuffle off and plays the genre from the first track`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = viewModel(
                genreId = 5L,
                genres = flowOf(listOf(createFakeGenre(5L, "Rock"))),
                tracks = flowOf(tracks),
                playbackController = playbackController,
            )

            viewModel.uiState.test {
                awaitItem() // Loading
                awaitItem() // Loaded
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.onPlayAll()

            verify(exactly = 1) { playbackController.setShuffleModeEnabled(false) }
            verify(exactly = 1) { playbackController.playQueue(tracks, 0) }
        }

    @Test
    fun `onShuffle with Loaded state starts a shuffled queue of the genre`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = viewModel(
            genreId = 5L,
            genres = flowOf(listOf(createFakeGenre(5L, "Rock"))),
            tracks = flowOf(tracks),
            playbackController = playbackController,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onShuffle()

        verify(exactly = 1) { playbackController.playQueueShuffled(tracks) }
        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
    }

    @Test
    fun `onTrackClick plays the genre from the tapped row`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"), createFakeTrack(3, "Track 3"))
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = viewModel(
            genreId = 5L,
            genres = flowOf(listOf(createFakeGenre(5L, "Rock"))),
            tracks = flowOf(tracks),
            playbackController = playbackController,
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
    fun `play actions do nothing while Loading or NotFound`() = runTest(mainDispatcherRule.dispatcher) {
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = viewModel(
            genreId = 5L,
            genres = MutableSharedFlow(),
            tracks = MutableSharedFlow(),
            playbackController = playbackController,
        )

        viewModel.onPlayAll()
        viewModel.onShuffle()
        viewModel.onTrackClick(0)

        verify(exactly = 0) { playbackController.playQueue(any(), any(), any()) }
        verify(exactly = 0) { playbackController.playQueueShuffled(any()) }
    }
}
