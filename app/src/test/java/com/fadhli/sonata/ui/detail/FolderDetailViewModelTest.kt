package com.fadhli.sonata.ui.detail

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [FolderDetailViewModel]: Loading, Loaded (the folder row, its direct songs and the favorites), NotFound
 * for an unknown id, and the play all / shuffle / row-tap actions through [DetailPlayback].
 */
class FolderDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeFolder(id: Long, path: String): Folder = Folder(
        id = id,
        path = path,
        name = path.trimEnd('/').substringAfterLast('/'),
        parentPath = "",
        trackCount = 2,
        durationMs = 360_000L,
        representativeTrackId = 1L,
        representativeTrackUri = mockk<Uri>(),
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
    )

    private fun favoriteRepo(ids: Set<Long> = emptySet()): FavoriteRepository =
        mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(ids)
        }

    private fun viewModel(
        folderId: Long,
        folders: Flow<List<Folder>>,
        tracks: Flow<List<Track>>,
        favoriteIds: Set<Long> = emptySet(),
        playbackController: PlaybackController = mockk(relaxed = true),
    ): FolderDetailViewModel {
        val repository = mockk<MediaLibraryRepository> {
            every { folders() } returns folders
            every { tracksForFolder(folderId) } returns tracks
        }
        return FolderDetailViewModel(
            folderId = folderId,
            mediaLibraryRepository = repository,
            favoriteRepository = favoriteRepo(favoriteIds),
            playbackController = playbackController,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    // ========== State transitions ==========

    @Test
    fun `uiState starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            folderId = 5L,
            folders = MutableSharedFlow<List<Folder>>(),
            tracks = MutableSharedFlow<List<Track>>(),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FolderDetailUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with the folder, its direct tracks and favorites`() = runTest(mainDispatcherRule.dispatcher) {
        val folder = createFakeFolder(5L, "Music/Rock/")
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
        val viewModel = viewModel(
            folderId = 5L,
            folders = flowOf(listOf(createFakeFolder(4L, "Music/Jazz/"), folder)),
            tracks = flowOf(tracks),
            favoriteIds = setOf(2L),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(FolderDetailUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                FolderDetailUiState.Loaded(folder = folder, tracks = tracks, favoriteTrackIds = setOf(2L)),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the storage root loads by its id like any other folder`() = runTest(mainDispatcherRule.dispatcher) {
        val root = createFakeFolder(0L, "")
        val tracks = listOf(createFakeTrack(7, "Loose"))
        val viewModel = viewModel(
            folderId = 0L,
            folders = flowOf(listOf(createFakeFolder(5L, "Music/"), root)),
            tracks = flowOf(tracks),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                FolderDetailUiState.Loaded(folder = root, tracks = tracks, favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to NotFound when the folder id is not in the library`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            folderId = 99L,
            folders = flowOf(listOf(createFakeFolder(5L, "Music/Rock/"))),
            tracks = flowOf(emptyList()),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(FolderDetailUiState.NotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Playback actions ==========

    @Test
    fun `onPlayAll with Loaded state turns shuffle off and plays the folder from the first track`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = viewModel(
                folderId = 5L,
                folders = flowOf(listOf(createFakeFolder(5L, "Music/Rock/"))),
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
    fun `onShuffle with Loaded state starts a shuffled queue of the folder`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"))
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = viewModel(
            folderId = 5L,
            folders = flowOf(listOf(createFakeFolder(5L, "Music/Rock/"))),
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
    fun `onTrackClick plays the folder from the tapped row`() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = listOf(createFakeTrack(1, "Track 1"), createFakeTrack(2, "Track 2"), createFakeTrack(3, "Track 3"))
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = viewModel(
            folderId = 5L,
            folders = flowOf(listOf(createFakeFolder(5L, "Music/Rock/"))),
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
            folderId = 5L,
            folders = MutableSharedFlow(),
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
