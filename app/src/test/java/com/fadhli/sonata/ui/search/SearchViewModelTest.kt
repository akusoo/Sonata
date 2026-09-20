package com.fadhli.sonata.ui.search

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [SearchViewModel]'s state management and [matchesQuery]'s filtering logic:
 * initial loading state, transition to loaded state with filtered results based on
 * query changes, and the toggle favorite functionality.
 */
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeTrack(
        id: Long,
        title: String,
        artist: String = "Artist $id",
        album: String = "Album $id",
    ): Track {
        return Track(
            id = id,
            title = title,
            artist = artist,
            artistId = 10 + id,
            album = album,
            albumId = 100 + id,
            durationMs = 180000,
            trackNumber = id.toInt(),
            dateAddedSeconds = 1234567890 + id * 10,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    // ========== Pure function tests for matchesQuery ==========

    @Test
    fun `matchesQuery with blank query returns false`() {
        val track = createFakeTrack(1, "Evening Drive")
        assertThat(matchesQuery(track, "")).isFalse()
    }

    @Test
    fun `matchesQuery with all-whitespace query returns false`() {
        val track = createFakeTrack(1, "Evening Drive")
        assertThat(matchesQuery(track, "   ")).isFalse()
    }

    @Test
    fun `matchesQuery with case-insensitive title match returns true`() {
        val track = createFakeTrack(1, "Evening Drive")
        assertThat(matchesQuery(track, "drive")).isTrue()
        assertThat(matchesQuery(track, "DRIVE")).isTrue()
        assertThat(matchesQuery(track, "DriVe")).isTrue()
    }

    @Test
    fun `matchesQuery with title-only match returns true`() {
        val track = createFakeTrack(
            1,
            title = "Sunset Boulevard",
            artist = "Unknown Artist",
            album = "Jazz Collection",
        )
        assertThat(matchesQuery(track, "sunset")).isTrue()
        assertThat(matchesQuery(track, "boulevard")).isTrue()
    }

    @Test
    fun `matchesQuery with artist-only match returns true`() {
        val track = createFakeTrack(
            1,
            title = "Track 1",
            artist = "Coldplay",
            album = "Unknown Album",
        )
        assertThat(matchesQuery(track, "coldplay")).isTrue()
    }

    @Test
    fun `matchesQuery with album-only match returns true`() {
        val track = createFakeTrack(
            1,
            title = "Track 1",
            artist = "Unknown Artist",
            album = "Abbey Road",
        )
        assertThat(matchesQuery(track, "abbey")).isTrue()
    }

    @Test
    fun `matchesQuery with query matching multiple fields returns true`() {
        val track = createFakeTrack(
            1,
            title = "Coldplay Tribute",
            artist = "Coldplay",
            album = "Covers",
        )
        assertThat(matchesQuery(track, "coldplay")).isTrue()
    }

    @Test
    fun `matchesQuery with no match returns false`() {
        val track = createFakeTrack(
            1,
            title = "Evening Drive",
            artist = "The Beatles",
            album = "Album Name",
        )
        assertThat(matchesQuery(track, "xyz")).isFalse()
    }

    @Test
    fun `matchesQuery trims leading and trailing whitespace from query`() {
        val track = createFakeTrack(1, "Evening Drive")
        assertThat(matchesQuery(track, "  drive  ")).isTrue()
        assertThat(matchesQuery(track, "\tdrive\t")).isTrue()
    }

    // ========== ViewModel behavior tests ==========

    @Test
    fun `initial uiState is Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val viewModel = SearchViewModel(
            mediaLibraryRepository,
            favoriteRepository,
            playbackController = mockk(relaxed = true),
            filterDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(SearchUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState transitions to Loaded with empty query and empty results when repositories emit`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(
                    listOf(
                        createFakeTrack(1, "Track 1"),
                        createFakeTrack(2, "Track 2"),
                    )
                )
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = mockk(relaxed = true),
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(SearchUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(SearchUiState.Loaded::class.java)
                assertThat((loaded as SearchUiState.Loaded).query).isEmpty()
                assertThat(loaded.results).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onQueryChange with matching tracks updates uiState with filtered results`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(
                createFakeTrack(1, "Evening Drive"),
                createFakeTrack(2, "Morning Run"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(tracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = mockk(relaxed = true),
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(SearchUiState.Loading)
                // Initial state with empty query
                val initialLoaded = awaitItem()
                assertThat(initialLoaded).isInstanceOf(SearchUiState.Loaded::class.java)

                viewModel.onQueryChange("evening")

                val filtered = awaitItem()
                assertThat(filtered).isInstanceOf(SearchUiState.Loaded::class.java)
                assertThat((filtered as SearchUiState.Loaded).query).isEqualTo("evening")
                // Only "Evening Drive" should match
                assertThat(filtered.results).hasSize(1)
                assertThat(filtered.results[0].title).isEqualTo("Evening Drive")

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onQueryChange with zero matching tracks updates uiState with empty results but preserves query`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(
                createFakeTrack(1, "Evening Drive"),
                createFakeTrack(2, "Morning Run"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(tracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = mockk(relaxed = true),
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(SearchUiState.Loading)
                // Initial state
                awaitItem()

                viewModel.onQueryChange("xyz")

                val noMatch = awaitItem()
                assertThat(noMatch).isInstanceOf(SearchUiState.Loaded::class.java)
                assertThat((noMatch as SearchUiState.Loaded).query).isEqualTo("xyz")
                assertThat(noMatch.results).isEmpty()

                cancelAndIgnoreRemainingEvents()
            }
        }

    // ========== Text field source (queryText) ==========
    //
    // The search field must display text that updates synchronously with each
    // keystroke. When its value was echoed back through the async
    // combine/flowOn pipeline instead, Compose's text field saw a value that
    // lagged the edit, reset the cursor to position 0, and scrambled fast
    // typing ("Radiohead" -> "aiheaR"). These tests pin that queryText is
    // decoupled from that pipeline's latency.

    private fun createViewModel(tracks: List<Track>): SearchViewModel {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(tracks)
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        return SearchViewModel(
            mediaLibraryRepository,
            favoriteRepository,
            playbackController = mockk(relaxed = true),
            filterDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    @Test
    fun `queryText starts empty`() {
        val viewModel = createViewModel(emptyList())

        assertThat(viewModel.queryText).isEmpty()
    }

    @Test
    fun `queryText updates immediately with no uiState collector running`() {
        val viewModel = createViewModel(emptyList())

        viewModel.onQueryChange("abc")

        assertThat(viewModel.queryText).isEqualTo("abc")
    }

    @Test
    fun `queryText reflects every keystroke immediately while the filter pipeline lags behind`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(listOf(createFakeTrack(1, "Radiohead Live")))
            backgroundScope.launch { viewModel.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertThat((viewModel.uiState.value as SearchUiState.Loaded).query).isEmpty()

            // Type without ever advancing the scheduler. The filter pipeline is
            // queued on the test dispatcher and never gets to run between
            // keystrokes, which stands in for a filter slower than typing.
            var typed = ""
            "Radiohead".forEach { char ->
                typed += char
                viewModel.onQueryChange(typed)

                assertThat(viewModel.queryText).isEqualTo(typed)
                // The pipeline is still stale: proof the field does not depend on it.
                assertThat((viewModel.uiState.value as SearchUiState.Loaded).query).isEmpty()
            }

            // Once the pipeline runs it catches up to the final text; results are unaffected.
            testScheduler.advanceUntilIdle()
            val caughtUp = viewModel.uiState.value as SearchUiState.Loaded
            assertThat(caughtUp.query).isEqualTo("Radiohead")
            assertThat(caughtUp.results.map { it.title }).containsExactly("Radiohead Live")
            assertThat(viewModel.queryText).isEqualTo("Radiohead")
        }

    @Test
    fun `uiState includes favoriteTrackIds from repository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(
                createFakeTrack(1, "Track 1"),
                createFakeTrack(2, "Track 2"),
            )
            val favoritedIds = setOf(1L, 3L)
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(tracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(favoritedIds)
            }
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = mockk(relaxed = true),
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(SearchUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(SearchUiState.Loaded::class.java)
                assertThat((loaded as SearchUiState.Loaded).favoriteTrackIds).isEqualTo(favoritedIds)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onToggleFavorite calls repository toggleFavorite`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository>(relaxed = true) {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = mockk(relaxed = true),
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onToggleFavorite(123L)

            testScheduler.advanceUntilIdle()
            coVerify(exactly = 1) { favoriteRepository.toggleFavorite(123L) }
        }

    @Test
    fun `onPlayNextClick calls playbackController playNext with the track at index`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Evening Drive"),
                createFakeTrack(2, "Night Drive"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = playbackController,
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            var loadedResults: List<Track> = emptyList()
            viewModel.uiState.test {
                awaitItem() // Loading
                awaitItem() // Loaded, blank query -> empty results
                viewModel.onQueryChange("Drive")
                val loaded = awaitItem() as SearchUiState.Loaded
                loadedResults = loaded.results
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.onPlayNextClick(0)

            verify(exactly = 1) { playbackController.playNext(loadedResults[0]) }
        }

    @Test
    fun `onPlayNextClick is a no-op when index is out of bounds`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val playbackController = mockk<PlaybackController>(relaxed = true)
            val viewModel = SearchViewModel(
                mediaLibraryRepository,
                favoriteRepository,
                playbackController = playbackController,
                filterDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onPlayNextClick(0)

            testScheduler.advanceUntilIdle()
            verify(exactly = 0) { playbackController.playNext(any()) }
        }
}
