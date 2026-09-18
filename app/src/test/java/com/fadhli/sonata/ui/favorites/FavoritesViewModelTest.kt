package com.fadhli.sonata.ui.favorites

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [FavoritesViewModel]'s state management: initial loading state,
 * transition to loaded state, and the toggle favorite functionality that
 * removes a track from the list when unliked.
 */
class FavoritesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeTrack(id: Long, title: String): Track {
        return Track(
            id = id,
            title = title,
            artist = "Artist $id",
            artistId = 10 + id,
            album = "Album $id",
            albumId = 100 + id,
            durationMs = 180000,
            trackNumber = id.toInt(),
            dateAddedSeconds = 1234567890 + id * 10,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    @Test
    fun `initial uiState is Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(emptyList())
        }
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with empty list when repository emits empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(emptyList())
        }
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loading)
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loaded(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with tracks when repository emits tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeTracks = listOf(
            createFakeTrack(1, "Favorite 1"),
            createFakeTrack(2, "Favorite 2"),
        )
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(fakeTracks)
        }
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loading)
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loaded(fakeTracks))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits updated list when repository emits new tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val initialTracks = listOf(
            createFakeTrack(1, "Favorite 1"),
        )
        val updatedTracks = initialTracks + createFakeTrack(2, "Favorite 2")
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(initialTracks, updatedTracks)
        }
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loading)
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loaded(initialTracks))
            assertThat(awaitItem()).isEqualTo(FavoritesUiState.Loaded(updatedTracks))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onToggleFavorite calls repository toggleFavorite`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<FavoriteRepository>(relaxed = true) {
            every { favorites() } returns flowOf(emptyList())
        }
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = mockk(relaxed = true))

        viewModel.onToggleFavorite(123L)

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 1) { repository.toggleFavorite(123L) }
    }

    @Test
    fun `onPlayNextClick calls playbackController playNext with the track at index`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeTracks = listOf(createFakeTrack(1, "Favorite 1"), createFakeTrack(2, "Favorite 2"))
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(fakeTracks)
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = playbackController)

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayNextClick(1)

        verify(exactly = 1) { playbackController.playNext(fakeTracks[1]) }
    }

    @Test
    fun `onPlayNextClick is a no-op when index is out of bounds`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<FavoriteRepository> {
            every { favorites() } returns flowOf(listOf(createFakeTrack(1, "Favorite 1")))
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = FavoritesViewModel(favoriteRepository = repository, playbackController = playbackController)

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayNextClick(5)

        verify(exactly = 0) { playbackController.playNext(any()) }
    }
}
