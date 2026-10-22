package com.fadhli.sonata.ui.library

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.LibraryRescanner
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.library.RescanResult
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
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

    private fun createFakeTrack(id: Long, title: String, durationMs: Long = 180000): Track {
        return Track(
            id = id,
            title = title,
            artist = "Artist $id",
            artistId = 10 + id,
            album = "Album $id",
            albumId = 100 + id,
            durationMs = durationMs,
            trackNumber = id.toInt(),
            dateAddedSeconds = 1234567890 + id * 10,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    /**
     * A stateful fake, not a plain mockk stub: [PreferencesRepository.sortOrder]
     * / [PreferencesRepository.favoritesOnly] / [PreferencesRepository.sortDirection]
     * are backed by real [MutableStateFlow]s that [PreferencesRepository.setSortOrder] /
     * [PreferencesRepository.setFavoritesOnly] / [PreferencesRepository.setSortDirection]
     * actually update, so tests that exercise write-through (a change persisted via
     * the setter feeding back into uiState's own combine) work the same way they would
     * against the real DataStore-backed implementation.
     */
    private fun createFakePreferencesRepository(
        initialSortOrder: SortOrder = SortOrder.TITLE,
        initialFavoritesOnly: Boolean = false,
        initialSortDirection: SortDirection = SortDirection.DEFAULT,
    ): PreferencesRepository {
        val sortOrderFlow = MutableStateFlow(initialSortOrder)
        val favoritesOnlyFlow = MutableStateFlow(initialFavoritesOnly)
        val sortDirectionFlow = MutableStateFlow(initialSortDirection)
        return mockk {
            every { sortOrder } returns sortOrderFlow
            every { favoritesOnly } returns favoritesOnlyFlow
            every { sortDirection } returns sortDirectionFlow
            coEvery { setSortOrder(any()) } answers { sortOrderFlow.value = firstArg() }
            coEvery { setFavoritesOnly(any()) } answers { favoritesOnlyFlow.value = firstArg() }
            coEvery { setSortDirection(any()) } answers { sortDirectionFlow.value = firstArg() }
            coEvery { setSortAndFilter(any(), any(), any()) } answers {
                sortOrderFlow.value = firstArg()
                sortDirectionFlow.value = secondArg()
                favoritesOnlyFlow.value = thirdArg()
            }
        }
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
            playbackController = mockk(relaxed = true),
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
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
            playbackController = mockk(relaxed = true),
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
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
            playbackController = mockk(relaxed = true),
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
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
            playbackController = mockk(relaxed = true),
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(initialTracks, emptySet()))
            assertThat(awaitItem()).isEqualTo(LibraryUiState.Loaded(updatedTracks, emptySet()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Sort + favorites-only ==========

    @Test
    fun `initial Loaded state defaults to TITLE sort, favoritesOnly false, and title-sorted tracks`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Deliberately NOT in title order already — a bug that skips
            // sorting would emit them in this (Zeta, Alpha) order instead.
            val fakeTracks = listOf(
                createFakeTrack(1, "Zeta"),
                createFakeTrack(2, "Alpha"),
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
                playbackController = mockk(relaxed = true),
                preferencesRepository = createFakePreferencesRepository(),
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                loaded as LibraryUiState.Loaded
                assertThat(loaded.sortOrder).isEqualTo(SortOrder.TITLE)
                assertThat(loaded.favoritesOnly).isFalse()
                assertThat(loaded.tracks.map { it.title }).containsExactly("Alpha", "Zeta").inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSortOrderChange re-sorts tracks and updates sortOrder`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha", durationMs = 300000),
                createFakeTrack(2, "Bravo", durationMs = 100000),
                createFakeTrack(3, "Charlie", durationMs = 200000),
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
                playbackController = mockk(relaxed = true),
                preferencesRepository = createFakePreferencesRepository(),
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                awaitItem() // initial Loaded, title-sorted

                viewModel.onSortOrderChange(SortOrder.DURATION)

                val resorted = awaitItem()
                assertThat(resorted).isInstanceOf(LibraryUiState.Loaded::class.java)
                resorted as LibraryUiState.Loaded
                assertThat(resorted.sortOrder).isEqualTo(SortOrder.DURATION)
                // Shortest first: Bravo (100000), Charlie (200000), Alpha (300000).
                assertThat(resorted.tracks.map { it.title })
                    .containsExactly("Bravo", "Charlie", "Alpha").inOrder()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onFavoritesOnlyChange true filters tracks to favorites and sets favoritesOnly true`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha"),
                createFakeTrack(2, "Bravo"),
                createFakeTrack(3, "Charlie"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(setOf(1L, 3L))
            }
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = createFakePreferencesRepository(),
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                awaitItem() // initial Loaded, unfiltered

                viewModel.onFavoritesOnlyChange(true)

                val filtered = awaitItem()
                assertThat(filtered).isInstanceOf(LibraryUiState.Loaded::class.java)
                filtered as LibraryUiState.Loaded
                assertThat(filtered.favoritesOnly).isTrue()
                assertThat(filtered.tracks.map { it.title }).containsExactly("Alpha", "Charlie").inOrder()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onFavoritesOnlyChange false after true restores the full sorted list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha"),
                createFakeTrack(2, "Bravo"),
                createFakeTrack(3, "Charlie"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(setOf(1L, 3L))
            }
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = createFakePreferencesRepository(),
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                awaitItem() // initial Loaded, unfiltered

                viewModel.onFavoritesOnlyChange(true)
                awaitItem() // filtered down to favorites

                viewModel.onFavoritesOnlyChange(false)

                val restored = awaitItem()
                assertThat(restored).isInstanceOf(LibraryUiState.Loaded::class.java)
                restored as LibraryUiState.Loaded
                assertThat(restored.favoritesOnly).isFalse()
                assertThat(restored.tracks.map { it.title })
                    .containsExactly("Alpha", "Bravo", "Charlie").inOrder()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `initial Loaded state reflects sort order and favoritesOnly already persisted in PreferencesRepository`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Deliberately not TITLE/false — a bug that falls back to the old
            // hardcoded defaults instead of reading PreferencesRepository
            // would still pass a same-as-default assertion.
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha"),
                createFakeTrack(2, "Bravo"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(setOf(2L))
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortOrder = SortOrder.ARTIST,
                initialFavoritesOnly = true,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                loaded as LibraryUiState.Loaded
                assertThat(loaded.sortOrder).isEqualTo(SortOrder.ARTIST)
                assertThat(loaded.favoritesOnly).isTrue()
                // favoritesOnly=true filters to the one favorited track.
                assertThat(loaded.tracks.map { it.title }).containsExactly("Bravo")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSortOrderChange calls preferencesRepository setSortOrder with the new value`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository()
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onSortOrderChange(SortOrder.ARTIST)

            testScheduler.advanceUntilIdle()
            coVerify(exactly = 1) { preferencesRepository.setSortOrder(SortOrder.ARTIST) }
        }

    @Test
    fun `onFavoritesOnlyChange calls preferencesRepository setFavoritesOnly with the new value`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository()
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onFavoritesOnlyChange(true)

            testScheduler.advanceUntilIdle()
            coVerify(exactly = 1) { preferencesRepository.setFavoritesOnly(true) }
        }

    @Test
    fun `onPlayNextClick calls playbackController playNext with the track at index`() = runTest(mainDispatcherRule.dispatcher) {
        val fakeTracks = listOf(createFakeTrack(1, "Song 1"), createFakeTrack(2, "Song 2"))
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(fakeTracks)
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
            playbackController = playbackController,
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
        )

        var loadedTracks: List<Track> = emptyList()
        viewModel.uiState.test {
            awaitItem() // Loading
            val loaded = awaitItem() as LibraryUiState.Loaded
            loadedTracks = loaded.tracks
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayNextClick(0)

        verify(exactly = 1) { playbackController.playNext(loadedTracks[0]) }
    }

    @Test
    fun `onPlayNextClick is a no-op when index is out of bounds`() = runTest(mainDispatcherRule.dispatcher) {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(createFakeTrack(1, "Song 1")))
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        val playbackController = mockk<PlaybackController>(relaxed = true)
        val viewModel = LibraryViewModel(
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
            playbackController = playbackController,
            preferencesRepository = createFakePreferencesRepository(),
            libraryRescanner = mockk(relaxed = true),
            sortDispatcher = mainDispatcherRule.dispatcher,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            awaitItem() // Loaded
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.onPlayNextClick(5)

        verify(exactly = 0) { playbackController.playNext(any()) }
    }

    // ========== sortAndFilterTracks with direction ==========

    @Test
    fun `sortAndFilterTracks with DEFAULT direction equals old behavior`() {
        val fakeTracks = listOf(
            createFakeTrack(1, "Zeta"),
            createFakeTrack(2, "Alpha"),
            createFakeTrack(3, "Charlie"),
        )

        val result = sortAndFilterTracks(fakeTracks, emptySet(), SortOrder.TITLE, false, SortDirection.DEFAULT)

        assertThat(result.map { it.title }).containsExactly("Alpha", "Charlie", "Zeta").inOrder()
    }

    @Test
    fun `sortAndFilterTracks with REVERSED direction reverses the sort order`() {
        val fakeTracks = listOf(
            createFakeTrack(1, "Zeta"),
            createFakeTrack(2, "Alpha"),
            createFakeTrack(3, "Charlie"),
        )

        val result = sortAndFilterTracks(fakeTracks, emptySet(), SortOrder.TITLE, false, SortDirection.REVERSED)

        assertThat(result.map { it.title }).containsExactly("Zeta", "Charlie", "Alpha").inOrder()
    }

    @Test
    fun `sortAndFilterTracks REVERSED applies to DURATION sort`() {
        val fakeTracks = listOf(
            createFakeTrack(1, "Short", durationMs = 100000),
            createFakeTrack(2, "Long", durationMs = 300000),
            createFakeTrack(3, "Medium", durationMs = 200000),
        )

        val defaultResult = sortAndFilterTracks(fakeTracks, emptySet(), SortOrder.DURATION, false, SortDirection.DEFAULT)
        val reversedResult = sortAndFilterTracks(fakeTracks, emptySet(), SortOrder.DURATION, false, SortDirection.REVERSED)

        assertThat(defaultResult.map { it.title }).containsExactly("Short", "Medium", "Long").inOrder()
        assertThat(reversedResult.map { it.title }).containsExactly("Long", "Medium", "Short").inOrder()
    }

    @Test
    fun `sortAndFilterTracks REVERSED flips ARTIST ALBUM and DATE_ADDED too`() {
        // createFakeTrack: artist and album names grow with the id, and so does dateAddedSeconds.
        val tracks = listOf(createFakeTrack(2, "B"), createFakeTrack(3, "C"), createFakeTrack(1, "A"))

        fun ids(order: SortOrder, direction: SortDirection) =
            sortAndFilterTracks(tracks, emptySet(), order, false, direction).map { it.id }

        assertThat(ids(SortOrder.ARTIST, SortDirection.DEFAULT)).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(ids(SortOrder.ARTIST, SortDirection.REVERSED)).containsExactly(3L, 2L, 1L).inOrder()
        assertThat(ids(SortOrder.ALBUM, SortDirection.DEFAULT)).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(ids(SortOrder.ALBUM, SortDirection.REVERSED)).containsExactly(3L, 2L, 1L).inOrder()
        // DATE_ADDED's natural order is newest first, so REVERSED is oldest first.
        assertThat(ids(SortOrder.DATE_ADDED, SortDirection.DEFAULT)).containsExactly(3L, 2L, 1L).inOrder()
        assertThat(ids(SortOrder.DATE_ADDED, SortDirection.REVERSED)).containsExactly(1L, 2L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks REVERSED with favoritesOnly filters first then reverses`() {
        val fakeTracks = listOf(
            createFakeTrack(1, "Zeta"),
            createFakeTrack(2, "Alpha"),
            createFakeTrack(3, "Charlie"),
        )
        val favoriteIds = setOf(1L, 3L)

        val result = sortAndFilterTracks(fakeTracks, favoriteIds, SortOrder.TITLE, true, SortDirection.REVERSED)

        // Should filter to Charlie (3) and Zeta (1), then reverse: Zeta, Charlie
        assertThat(result.map { it.title }).containsExactly("Zeta", "Charlie").inOrder()
    }

    @Test
    fun `sortAndFilterTracks DEFAULT parameter maintains backward compatibility`() {
        val fakeTracks = listOf(
            createFakeTrack(1, "Zeta"),
            createFakeTrack(2, "Alpha"),
        )

        // Call without direction parameter (should default to DEFAULT)
        val result = sortAndFilterTracks(fakeTracks, emptySet(), SortOrder.TITLE, false)

        assertThat(result.map { it.title }).containsExactly("Alpha", "Zeta").inOrder()
    }

    // ========== Sort direction in uiState ==========

    @Test
    fun `initial Loaded state carries sortDirection from PreferencesRepository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Track 1"),
                createFakeTrack(2, "Track 2"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortDirection = SortDirection.DEFAULT,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                loaded as LibraryUiState.Loaded
                assertThat(loaded.sortDirection).isEqualTo(SortDirection.DEFAULT)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `initial Loaded state carries REVERSED sortDirection when persisted`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Track 1"),
                createFakeTrack(2, "Track 2"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortDirection = SortDirection.REVERSED,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                loaded as LibraryUiState.Loaded
                assertThat(loaded.sortDirection).isEqualTo(SortDirection.REVERSED)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `REVERSED sortDirection reverses the track order in loaded state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha"),
                createFakeTrack(2, "Bravo"),
                createFakeTrack(3, "Charlie"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortOrder = SortOrder.TITLE,
                initialSortDirection = SortDirection.REVERSED,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val loaded = awaitItem()
                assertThat(loaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                loaded as LibraryUiState.Loaded
                // With TITLE sort and REVERSED direction: Z to A
                assertThat(loaded.tracks.map { it.title }).containsExactly("Charlie", "Bravo", "Alpha").inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `sortDirection change in PreferencesRepository is reflected in next uiState emission`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeTracks = listOf(
                createFakeTrack(1, "Alpha"),
                createFakeTrack(2, "Bravo"),
            )
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(fakeTracks)
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortOrder = SortOrder.TITLE,
                initialSortDirection = SortDirection.DEFAULT,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                val initialLoaded = awaitItem()
                assertThat(initialLoaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                initialLoaded as LibraryUiState.Loaded
                assertThat(initialLoaded.sortDirection).isEqualTo(SortDirection.DEFAULT)
                assertThat(initialLoaded.tracks.map { it.title }).containsExactly("Alpha", "Bravo").inOrder()

                // Simulate a preference change to REVERSED
                preferencesRepository.setSortDirection(SortDirection.REVERSED)

                val reversedLoaded = awaitItem()
                assertThat(reversedLoaded).isInstanceOf(LibraryUiState.Loaded::class.java)
                reversedLoaded as LibraryUiState.Loaded
                assertThat(reversedLoaded.sortDirection).isEqualTo(SortDirection.REVERSED)
                // Tracks should be reversed: Bravo, Alpha
                assertThat(reversedLoaded.tracks.map { it.title }).containsExactly("Bravo", "Alpha").inOrder()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onApplySortFilter writes sort order, direction and favorites filter together`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository()
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onApplySortFilter(SortFilterDraft(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true))

            testScheduler.advanceUntilIdle()
            coVerify(exactly = 1) {
                preferencesRepository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, true)
            }
            // One atomic write, not three separate ones (each would re-sort the library).
            coVerify(exactly = 0) { preferencesRepository.setSortOrder(any()) }
            coVerify(exactly = 0) { preferencesRepository.setSortDirection(any()) }
            coVerify(exactly = 0) { preferencesRepository.setFavoritesOnly(any()) }
        }

    @Test
    fun `onApplySortFilter with the default draft writes the defaults back`() =
        runTest(mainDispatcherRule.dispatcher) {
            val mediaLibraryRepository = mockk<MediaLibraryRepository> {
                every { tracks() } returns flowOf(emptyList())
            }
            val favoriteRepository = mockk<FavoriteRepository> {
                every { favoriteTrackIds() } returns flowOf(emptySet())
            }
            val preferencesRepository = createFakePreferencesRepository(
                initialSortOrder = SortOrder.DURATION,
                initialFavoritesOnly = true,
                initialSortDirection = SortDirection.REVERSED,
            )
            val viewModel = LibraryViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = mockk(relaxed = true),
                preferencesRepository = preferencesRepository,
                libraryRescanner = mockk(relaxed = true),
                sortDispatcher = mainDispatcherRule.dispatcher,
            )

            viewModel.onApplySortFilter(SortFilterDraft())

            testScheduler.advanceUntilIdle()
            coVerify(exactly = 1) {
                preferencesRepository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, false)
            }
        }

    // ========== Rescan library (i14) ==========

    private fun createRescanViewModel(
        libraryRescanner: LibraryRescanner,
        libraryTracks: List<Track> = listOf(createFakeTrack(1, "Song 1")),
    ): LibraryViewModel = LibraryViewModel(
        mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(libraryTracks)
        },
        favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        },
        playbackController = mockk(relaxed = true),
        preferencesRepository = createFakePreferencesRepository(),
        libraryRescanner = libraryRescanner,
        sortDispatcher = mainDispatcherRule.dispatcher,
    )

    @Test
    fun `rescan sets isRescanning while the scan runs and clears it when the scan finishes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val tracks = listOf(createFakeTrack(1, "Song 1"))
            val scanGate = CompletableDeferred<RescanResult>()
            val libraryRescanner = mockk<LibraryRescanner> {
                coEvery { rescan() } coAnswers { scanGate.await() }
            }
            val viewModel = createRescanViewModel(libraryRescanner, libraryTracks = tracks)

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(LibraryUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    LibraryUiState.Loaded(tracks, emptySet(), isRescanning = false),
                )

                viewModel.rescan()
                assertThat(awaitItem()).isEqualTo(
                    LibraryUiState.Loaded(tracks, emptySet(), isRescanning = true),
                )

                scanGate.complete(RescanResult(pathsSent = 1, timedOut = false))
                assertThat(awaitItem()).isEqualTo(
                    LibraryUiState.Loaded(tracks, emptySet(), isRescanning = false),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `rescan emits the scanner's result as a one-shot event`() = runTest(mainDispatcherRule.dispatcher) {
        val libraryRescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } returns RescanResult(pathsSent = 3, timedOut = false)
        }
        val viewModel = createRescanViewModel(libraryRescanner)

        viewModel.rescanResults.test {
            viewModel.rescan()
            assertThat(awaitItem()).isEqualTo(RescanResult(pathsSent = 3, timedOut = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a timed-out rescan surfaces as a result with timedOut true`() = runTest(mainDispatcherRule.dispatcher) {
        val libraryRescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } returns RescanResult(pathsSent = 2, timedOut = true)
        }
        val viewModel = createRescanViewModel(libraryRescanner)

        viewModel.rescanResults.test {
            viewModel.rescan()
            val result = awaitItem()
            assertThat(result.timedOut).isTrue()
            assertThat(result).isEqualTo(RescanResult(pathsSent = 2, timedOut = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a rescan that throws does not crash and surfaces as a failed result`() = runTest(mainDispatcherRule.dispatcher) {
        val libraryRescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } throws SecurityException("no access")
        }
        val viewModel = createRescanViewModel(libraryRescanner)

        viewModel.rescanResults.test {
            viewModel.rescan()
            assertThat(awaitItem()).isEqualTo(RescanResult(pathsSent = 0, timedOut = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a second rescan while one is running is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val scanGate = CompletableDeferred<RescanResult>()
        val libraryRescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } coAnswers { scanGate.await() }
        }
        val viewModel = createRescanViewModel(libraryRescanner)

        viewModel.rescanResults.test {
            // Both calls land before the first scan's coroutine has run: the guard must be
            // set synchronously in rescan(), not inside the launched coroutine.
            viewModel.rescan()
            viewModel.rescan()

            scanGate.complete(RescanResult(pathsSent = 2, timedOut = false))
            assertThat(awaitItem()).isEqualTo(RescanResult(pathsSent = 2, timedOut = false))
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { libraryRescanner.rescan() }
    }

    @Test
    fun `rescan can run again once the previous scan has finished`() = runTest(mainDispatcherRule.dispatcher) {
        val libraryRescanner = mockk<LibraryRescanner> {
            coEvery { rescan() } returns RescanResult(pathsSent = 1, timedOut = false)
        }
        val viewModel = createRescanViewModel(libraryRescanner)

        viewModel.rescanResults.test {
            viewModel.rescan()
            awaitItem()
            viewModel.rescan()
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 2) { libraryRescanner.rescan() }
    }
}
