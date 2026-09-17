package com.fadhli.sonata.ui.library

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [LibraryViewModel]'s state management: initial loading state and
 * transition to loaded state when tracks emit from the repository.
 */
class LibraryViewModelTest {

    // Without this, viewModelScope.launch (which stateIn's combine runs
    // through) has no Dispatchers.Main set up, and a fast multi-value
    // flowOf(...) combined via combine() can emit out of the order these
    // tests expect — see docs/ROADMAP.md's "Playlist CRUD screens" entry
    // for the real bug this exact gap already caused once.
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
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with empty list when repository emits empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(emptyList(), emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with tracks when repository emits tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeTracks = listOf(
            createFakeTrack(1, "Song 1"),
            createFakeTrack(2, "Song 2"),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(fakeTracks)
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(fakeTracks, emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits updated list when repository emits new tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val initialTracks = listOf(
            createFakeTrack(1, "Song 1"),
        )
        val updatedTracks = initialTracks + createFakeTrack(2, "Song 2")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(initialTracks, updatedTracks)
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(initialTracks, emptySet()))
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(updatedTracks, emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
