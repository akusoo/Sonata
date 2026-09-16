package com.fadhli.sonata.ui.library

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Covers [LibraryViewModel]'s state management: initial loading state and
 * transition to loaded state when tracks emit from the repository.
 */
class LibraryViewModelTest {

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
    fun `initial uiState is Loading`() = runTest {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val viewModel = LibraryViewModel(mediaLibraryRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with empty list when repository emits empty list`() = runTest {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val viewModel = LibraryViewModel(mediaLibraryRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with tracks when repository emits tracks`() = runTest {
        val fakeTracks = listOf(
            createFakeTrack(1, "Song 1"),
            createFakeTrack(2, "Song 2"),
        )
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(fakeTracks)
        }
        val viewModel = LibraryViewModel(mediaLibraryRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(fakeTracks))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits updated list when repository emits new tracks`() = runTest {
        val initialTracks = listOf(
            createFakeTrack(1, "Song 1"),
        )
        val updatedTracks = initialTracks + createFakeTrack(2, "Song 2")
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(initialTracks, updatedTracks)
        }
        val viewModel = LibraryViewModel(mediaLibraryRepository = repository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(initialTracks))
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(updatedTracks))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
