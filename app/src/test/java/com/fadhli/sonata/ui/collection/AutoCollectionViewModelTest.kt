package com.fadhli.sonata.ui.collection

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playcount.MOST_PLAYED_PAGE_LIMIT
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers [AutoCollectionViewModel] for both kinds:
 * - Loading, then Loaded, for each kind
 * - "recently added" re-emits when the library changes (a track added, or one deleted from disk)
 * - "most played" re-emits when the play counts change, and reads the 100-track page from [PlayCountRepository]
 * - favorited track ids are passed through
 * - an empty collection is Loaded with no tracks, not a stuck Loading
 * - "never played" (i53-b): the library minus the LISTENED track ids, re-emitting when a listen is recorded, so the
 *   track leaves the list; "all caught up" (every track listened) is Loaded and empty
 *
 * The repositories are mocked at their boundary. The "most played" page joins the library inside
 * [PlayCountRepository.mostPlayed] (covered by `PlayCountRepositoryTest`), so these tests drive it through its flow.
 * "Never played" reads the listened-only ids from [ListenRepository.listenedTrackIds]; the DAO side of that
 * (a listen landing re-emits the ids) is pinned in `ListenDaoTest`.
 */
class AutoCollectionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // ========== Loading ==========

    @Test
    fun `recently added starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            AutoCollection.RECENTLY_ADDED,
            library = MutableSharedFlow(),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `most played starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            AutoCollection.MOST_PLAYED,
            mostPlayed = MutableSharedFlow(),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Loaded per kind ==========

    @Test
    fun `recently added goes Loading then Loaded with the library newest first`() = runTest(mainDispatcherRule.dispatcher) {
        val older = track(1L, "Older", dateAddedSeconds = 100L)
        val middle = track(2L, "Middle", dateAddedSeconds = 200L)
        val newest = track(3L, "Newest", dateAddedSeconds = 300L)
        val viewModel = viewModel(
            AutoCollection.RECENTLY_ADDED,
            library = flowOf(listOf(older, newest, middle)),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(newest, middle, older), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `most played goes Loading then Loaded with the page from mostPlayed`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "Most tapped")
        val second = track(2L, "Second")
        val viewModel = viewModel(
            AutoCollection.MOST_PLAYED,
            mostPlayed = flowOf(listOf(first, second)),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(first, second), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Re-emission ==========

    @Test
    fun `recently added re-emits when a track is added to the library`() = runTest(mainDispatcherRule.dispatcher) {
        val original = track(1L, "Original", dateAddedSeconds = 100L)
        val added = track(2L, "Added", dateAddedSeconds = 200L)
        val library = MutableStateFlow(listOf(original))
        val viewModel = viewModel(AutoCollection.RECENTLY_ADDED, library = library)

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(original), favoriteTrackIds = emptySet()),
            )

            library.value = listOf(original, added)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(added, original), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `recently added drops a track that is deleted from the library`() = runTest(mainDispatcherRule.dispatcher) {
        val kept = track(2L, "Kept", dateAddedSeconds = 200L)
        val deleted = track(1L, "Deleted", dateAddedSeconds = 100L)
        val library = MutableStateFlow(listOf(deleted, kept))
        val viewModel = viewModel(AutoCollection.RECENTLY_ADDED, library = library)

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(kept, deleted), favoriteTrackIds = emptySet()),
            )

            library.value = listOf(kept)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(kept), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `most played re-emits when the play counts change the order`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "First")
        val second = track(2L, "Second")
        val page = MutableStateFlow(listOf(first, second))
        val viewModel = viewModel(AutoCollection.MOST_PLAYED, mostPlayed = page)

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(first, second), favoriteTrackIds = emptySet()),
            )

            // A new tap moves track 2 above track 1.
            page.value = listOf(second, first)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(second, first), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Favorites ==========

    @Test
    fun `favorited track ids are passed through for recently added`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "First", dateAddedSeconds = 200L)
        val second = track(2L, "Second", dateAddedSeconds = 100L)
        val viewModel = viewModel(
            AutoCollection.RECENTLY_ADDED,
            library = flowOf(listOf(first, second)),
            favoriteIds = setOf(2L),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(first, second), favoriteTrackIds = setOf(2L)),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `favorited track ids are passed through for most played`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "First")
        val viewModel = viewModel(
            AutoCollection.MOST_PLAYED,
            mostPlayed = flowOf(listOf(first)),
            favoriteIds = setOf(1L),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(first), favoriteTrackIds = setOf(1L)),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Empty ==========

    @Test
    fun `an empty recently added collection is Loaded with no tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(AutoCollection.RECENTLY_ADDED, library = flowOf(emptyList()))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty most played collection is Loaded with no tracks`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(AutoCollection.MOST_PLAYED, mostPlayed = flowOf(emptyList()))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Never played (i53-b) ==========

    @Test
    fun `never played starts in Loading`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(
            AutoCollection.NEVER_PLAYED,
            library = MutableSharedFlow(),
            listened = MutableSharedFlow(),
        )

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `never played goes Loading then Loaded with the library minus the listened tracks, newest first`() =
        runTest(mainDispatcherRule.dispatcher) {
            val heard = track(1L, "Heard", dateAddedSeconds = 300L)
            val unheardNewer = track(2L, "Unheard newer", dateAddedSeconds = 200L)
            val unheardOlder = track(3L, "Unheard older", dateAddedSeconds = 100L)
            val viewModel = viewModel(
                AutoCollection.NEVER_PLAYED,
                library = flowOf(listOf(unheardOlder, heard, unheardNewer)),
                listened = flowOf(listOf(1L)),
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
                assertThat(awaitItem()).isEqualTo(
                    AutoCollectionUiState.Loaded(tracks = listOf(unheardNewer, unheardOlder), favoriteTrackIds = emptySet()),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `never played re-emits so a track leaves the list when a listen is recorded`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "First", dateAddedSeconds = 200L)
        val second = track(2L, "Second", dateAddedSeconds = 100L)
        val listened = MutableStateFlow(emptyList<Long>())
        val viewModel = viewModel(
            AutoCollection.NEVER_PLAYED,
            library = flowOf(listOf(first, second)),
            listened = listened,
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(first, second), favoriteTrackIds = emptySet()),
            )

            // The first track is played past the threshold: the listened-only ids now include it.
            listened.value = listOf(1L)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(second), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `never played re-emits when a track is added to the library and has no listen`() = runTest(mainDispatcherRule.dispatcher) {
        val original = track(1L, "Original", dateAddedSeconds = 100L)
        val added = track(2L, "Added", dateAddedSeconds = 200L)
        val library = MutableStateFlow(listOf(original))
        val viewModel = viewModel(AutoCollection.NEVER_PLAYED, library = library, listened = flowOf(emptyList()))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(original), favoriteTrackIds = emptySet()),
            )

            library.value = listOf(original, added)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(added, original), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a listened track does not come back when the library changes`() = runTest(mainDispatcherRule.dispatcher) {
        val heard = track(1L, "Heard", dateAddedSeconds = 100L)
        val unheard = track(2L, "Unheard", dateAddedSeconds = 200L)
        val added = track(3L, "Added", dateAddedSeconds = 300L)
        val library = MutableStateFlow(listOf(heard, unheard))
        val viewModel = viewModel(AutoCollection.NEVER_PLAYED, library = library, listened = flowOf(listOf(1L)))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(unheard), favoriteTrackIds = emptySet()),
            )

            library.value = listOf(heard, unheard, added)

            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(added, unheard), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `never played does not recompute when the listened ids repeat as the same set`() =
        runTest(mainDispatcherRule.dispatcher) {
            val heard = track(1L, "Heard", dateAddedSeconds = 300L)
            val alsoHeard = track(2L, "Also heard", dateAddedSeconds = 200L)
            val unheard = track(3L, "Unheard", dateAddedSeconds = 100L)
            // Every pass of selectNeverPlayed iterates the library list once, so the iteration count is the number of
            // recomputations (the final stateIn dedupes equal Loaded values, so Loaded emissions can't show it).
            val library = CountingList(listOf(heard, alsoHeard, unheard))
            // A listens write (progress update) re-emits the ids; a SharedFlow, unlike a StateFlow, passes equal values.
            val listened = MutableSharedFlow<List<Long>>()
            val viewModel = viewModel(
                AutoCollection.NEVER_PLAYED,
                library = flowOf(library),
                listened = listened,
            )

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(AutoCollectionUiState.Loading)
                testScheduler.advanceUntilIdle() // let the upstream subscribe to `listened` before emitting
                listened.emit(listOf(1L, 2L))
                assertThat(awaitItem()).isEqualTo(
                    AutoCollectionUiState.Loaded(tracks = listOf(unheard), favoriteTrackIds = emptySet()),
                )
                assertThat(library.iterations).isEqualTo(1)

                // The same set again, in a different order: nothing changed, so the library must not be re-filtered.
                listened.emit(listOf(2L, 1L))
                testScheduler.advanceUntilIdle()

                assertThat(library.iterations).isEqualTo(1)
                expectNoEvents()
            }
        }

    @Test
    fun `never played passes favorited track ids through`() = runTest(mainDispatcherRule.dispatcher) {
        val heard = track(1L, "Heard", dateAddedSeconds = 200L)
        val unheard = track(2L, "Unheard", dateAddedSeconds = 100L)
        val viewModel = viewModel(
            AutoCollection.NEVER_PLAYED,
            library = flowOf(listOf(heard, unheard)),
            listened = flowOf(listOf(1L)),
            favoriteIds = setOf(2L),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = listOf(unheard), favoriteTrackIds = setOf(2L)),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty library is Loaded with no tracks for never played`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(AutoCollection.NEVER_PLAYED, library = flowOf(emptyList()), listened = flowOf(emptyList()))

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `when every track has been listened to, never played is Loaded and empty`() = runTest(mainDispatcherRule.dispatcher) {
        val first = track(1L, "First", dateAddedSeconds = 200L)
        val second = track(2L, "Second", dateAddedSeconds = 100L)
        val viewModel = viewModel(
            AutoCollection.NEVER_PLAYED,
            library = flowOf(listOf(first, second)),
            listened = flowOf(listOf(1L, 2L)),
        )

        viewModel.uiState.test {
            awaitItem() // Loading
            assertThat(awaitItem()).isEqualTo(
                AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ========== Helpers ==========

    /**
     * Builds the ViewModel with the repositories mocked at their boundary. The most-played repository is strict on
     * purpose: the page must ask for [MOST_PLAYED_PAGE_LIMIT] (100), not the strip's default of 10. [listened] is the
     * listened-only track ids from [ListenRepository.listenedTrackIds].
     */
    private fun viewModel(
        kind: AutoCollection,
        library: Flow<List<Track>> = flowOf(emptyList()),
        mostPlayed: Flow<List<Track>> = flowOf(emptyList()),
        listened: Flow<List<Long>> = flowOf(emptyList()),
        favoriteIds: Set<Long> = emptySet(),
    ): AutoCollectionViewModel {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns library
        }
        val playCountRepository = mockk<PlayCountRepository> {
            every { mostPlayed(MOST_PLAYED_PAGE_LIMIT) } returns mostPlayed
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(favoriteIds)
        }
        val listenRepository = mockk<ListenRepository> {
            every { listenedTrackIds() } returns listened
        }
        return AutoCollectionViewModel(
            kind = kind,
            mediaLibraryRepository = mediaLibraryRepository,
            playCountRepository = playCountRepository,
            favoriteRepository = favoriteRepository,
            listenRepository = listenRepository,
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    /** A read-only list that counts how many times it is iterated, to observe how often the library is re-processed. */
    private class CountingList(private val delegate: List<Track>) : AbstractList<Track>() {
        var iterations = 0
            private set

        override val size: Int get() = delegate.size

        override fun get(index: Int): Track = delegate[index]

        override fun iterator(): Iterator<Track> {
            iterations++
            return delegate.iterator()
        }
    }

    private fun track(id: Long, title: String, dateAddedSeconds: Long = 0L): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = dateAddedSeconds,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
