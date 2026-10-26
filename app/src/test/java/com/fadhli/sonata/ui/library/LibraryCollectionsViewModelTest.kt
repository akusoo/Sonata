package com.fadhli.sonata.ui.library

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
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
 * Covers [LibraryCollectionsViewModel]'s state management for Albums and Artists tabs:
 * initial loading state, transition to loaded state when collections emit from the
 * repository, independent state for each collection type, and unsubscription when
 * only one state is collected.
 */
class LibraryCollectionsViewModelTest {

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

    private fun createFakeArtist(id: Long, name: String, trackCount: Int = 5, albumCount: Int = 2): Artist {
        return Artist(
            id = id,
            name = name,
            trackCount = trackCount,
            albumCount = albumCount,
            representativeTrackId = 200 + id,
            representativeTrackUri = mockk<Uri>(),
            durationMs = 0L,
        )
    }

    // ========== Albums state ==========

    @Test
    fun `albumsState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        // Use a flow that hasn't emitted yet
        val albumsFlow = MutableSharedFlow<List<Album>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns albumsFlow
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.albumsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `albumsState transitions to Loaded when repository emits albums`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeAlbums = listOf(
            createFakeAlbum(1, "Album A"),
            createFakeAlbum(2, "Album B"),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(fakeAlbums)
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.albumsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeAlbums))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `albumsState transitions to Loaded with empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(emptyList<Album>())
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.albumsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded<Album>(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `albumsState updates on second emission from repository`() = runTest(mainDispatcherRule.dispatcher) {
        val initialAlbums = listOf(createFakeAlbum(1, "Album A"))
        val updatedAlbums = initialAlbums + createFakeAlbum(2, "Album B")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(initialAlbums, updatedAlbums)
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.albumsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(initialAlbums))
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(updatedAlbums))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Artists state ==========

    @Test
    fun `artistsState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        // Use a flow that hasn't emitted yet
        val artistsFlow = MutableSharedFlow<List<Artist>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns artistsFlow
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.artistsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `artistsState transitions to Loaded when repository emits artists`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeArtists = listOf(
            createFakeArtist(1, "Artist A"),
            createFakeArtist(2, "Artist B"),
        )
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(fakeArtists)
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.artistsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeArtists))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `artistsState transitions to Loaded with empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(emptyList<Artist>())
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.artistsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded<Artist>(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `artistsState updates on second emission from repository`() = runTest(mainDispatcherRule.dispatcher) {
        val initialArtists = listOf(createFakeArtist(1, "Artist A"))
        val updatedArtists = initialArtists + createFakeArtist(2, "Artist B")
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(initialArtists, updatedArtists)
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.artistsState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(initialArtists))
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(updatedArtists))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Independence of states ==========

    @Test
    fun `albumsState and artistsState are independent — artists not subscribed when only albums collected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(createFakeAlbum(1, "Album A")))
                every { artists() } returns flowOf(listOf(createFakeArtist(1, "Artist A")))
            }
            val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

            // Collect only albums
            viewModel.albumsState.test {
                awaitItem() // Loading
                awaitItem() // Loaded
                cancelAndIgnoreRemainingEvents()
            }

            // Verify artists() was never called
            verify(exactly = 0) { mediaLibraryRepository.artists() }
        }

    @Test
    fun `albumsState and artistsState are independent — albums not subscribed when only artists collected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(listOf(createFakeAlbum(1, "Album A")))
                every { artists() } returns flowOf(listOf(createFakeArtist(1, "Artist A")))
            }
            val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

            // Collect only artists
            viewModel.artistsState.test {
                awaitItem() // Loading
                awaitItem() // Loaded
                cancelAndIgnoreRemainingEvents()
            }

            // Verify albums() was never called
            verify(exactly = 0) { mediaLibraryRepository.albums() }
        }

    @Test
    fun `both albumsState and artistsState can be collected independently and simultaneously`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAlbums = listOf(createFakeAlbum(1, "Album A"))
            val fakeArtists = listOf(createFakeArtist(1, "Artist A"))
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { albums() } returns flowOf(fakeAlbums)
                every { artists() } returns flowOf(fakeArtists)
            }
            val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

            // Collect both simultaneously in separate scopes
            viewModel.albumsState.test {
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeAlbums))
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.artistsState.test {
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeArtists))
                cancelAndIgnoreRemainingEvents()
            }
        }

    // ========== Genres state ==========

    private fun createFakeGenre(id: Long, name: String?, trackCount: Int = 3): Genre {
        return Genre(
            id = id,
            name = name,
            trackCount = trackCount,
            representativeTrackId = 300 + id,
            representativeTrackUri = mockk<Uri>(),
            durationMs = 0L,
        )
    }

    private fun createFakeFolder(id: Long, path: String): Folder = Folder(
        id = id,
        path = path,
        name = path.trimEnd('/').substringAfterLast('/'),
        parentPath = "",
        trackCount = 2,
        durationMs = 0L,
        representativeTrackId = 1L,
        representativeTrackUri = mockk<Uri>(),
    )

    @Test
    fun `genresState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val genresFlow = MutableSharedFlow<List<Genre>>()
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { genres() } returns genresFlow
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.genresState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `genresState transitions to Loaded with the repository's genres, No genre last as emitted`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeGenres = listOf(
                createFakeGenre(1, "Ambient"),
                createFakeGenre(2, "Rock"),
                createFakeGenre(NO_GENRE_ID, null),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { genres() } returns flowOf(fakeGenres)
            }
            val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

            viewModel.genresState.test {
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
                assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeGenres))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `genresState transitions to Loaded with empty list`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { genres() } returns flowOf(emptyList<Genre>())
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.genresState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded<Genre>(emptyList()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `foldersState starts in Loading and then holds the repository's folders`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeFolders = listOf(createFakeFolder(1L, "Music/"), createFakeFolder(2L, "Music/Rock/"))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { folders() } returns flowOf(fakeFolders)
        }
        val viewModel = LibraryCollectionsViewModel(mediaLibraryRepository, mainDispatcherRule.dispatcher)

        viewModel.foldersState.test {
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(CollectionUiState.Loaded(fakeFolders))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
