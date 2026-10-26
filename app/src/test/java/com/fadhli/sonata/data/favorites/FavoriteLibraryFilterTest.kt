package com.fadhli.sonata.data.favorites

import app.cash.turbine.test
import com.fadhli.sonata.data.db.FavoriteDao
import com.fadhli.sonata.data.library.FakeMediaStore
import com.fadhli.sonata.data.library.LibraryFilter
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The library filter (i50-a) and favorites: a favorite whose track the filter hides is only left out of
 * the resolved list. Its stored row is never deleted or rewritten, and it comes back when the filter
 * clears. Runs the real [com.fadhli.sonata.data.library.MediaLibraryRepository] over a fake ContentResolver,
 * because the filter is applied there and [FavoriteRepository] must resolve through `tracks()`.
 */
class FavoriteLibraryFilterTest {

    @Before
    fun mockUriStatics() {
        FakeMediaStore.mockUriParse()
        FakeMediaStore.mockContentUris()
    }

    @After
    fun unmockUriStatics() {
        FakeMediaStore.unmockAll()
    }

    @Test
    fun `a favorite hidden by the filter leaves favorites, stays stored, and returns when the filter clears`() = runTest {
        val resolver = FakeMediaStore.resolver(
            listOf(
                FakeMediaStore.row(id = 1L, title = "Voice note", durationMs = 10_000L, folder = "Recordings/"),
                FakeMediaStore.row(id = 2L, title = "Song", durationMs = 200_000L, folder = "Music/"),
            ),
        )
        val filter = MutableStateFlow(LibraryFilter(minDurationSeconds = 30))
        val library = FakeMediaStore.libraryOver(resolver, filter, backgroundScope, UnconfinedTestDispatcher(testScheduler))
        // Most recently liked first, as favoriteTrackIds() orders them. Track 1 is the hidden voice note.
        val storedFavoriteIds = MutableStateFlow(listOf(1L, 2L))
        val favoriteDao = mockk<FavoriteDao> {
            every { favoriteTrackIds() } returns storedFavoriteIds
        }
        val repository = FavoriteRepository(favoriteDao, library)

        repository.favorites().test {
            assertThat(awaitItem().map { it.id }).containsExactly(2L)

            filter.value = LibraryFilter.NONE
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()

            cancelAndIgnoreRemainingEvents()
        }

        // Nothing was deleted or rewritten: the stored favorite rows are exactly as they were.
        assertThat(storedFavoriteIds.value).containsExactly(1L, 2L).inOrder()
        assertThat(repository.favoriteTrackIds().first()).containsExactly(1L, 2L)
        coVerify(exactly = 0) { favoriteDao.removeFavorite(any()) }
        coVerify(exactly = 0) { favoriteDao.addFavorite(any()) }
    }
}
