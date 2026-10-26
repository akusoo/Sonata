package com.fadhli.sonata.data.playlist

import app.cash.turbine.test
import com.fadhli.sonata.data.db.PlaylistDao
import com.fadhli.sonata.data.db.PlaylistTrackCount
import com.fadhli.sonata.data.db.PlaylistTrackEntity
import com.fadhli.sonata.data.library.FakeMediaStore
import com.fadhli.sonata.data.library.LibraryFilter
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The library filter (i50-a) and playlists: an entry whose track the filter hides is only left out of the
 * resolved playlist. Its stored row is never removed or rewritten, and it comes back when the filter clears.
 * Runs the real [MediaLibraryRepository] over a fake ContentResolver, because the filter is applied there.
 */
class PlaylistLibraryFilterTest {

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
    fun `a playlist entry hidden by the filter stays in the playlist and returns when the filter clears`() = runTest {
        val resolver = FakeMediaStore.resolver(
            listOf(
                FakeMediaStore.row(id = 1L, title = "Voice note", durationMs = 10_000L, folder = "Recordings/"),
                FakeMediaStore.row(id = 2L, title = "Song", durationMs = 200_000L, folder = "Music/"),
            ),
        )
        val filter = MutableStateFlow(LibraryFilter(minDurationSeconds = 30))
        val library = FakeMediaStore.libraryOver(resolver, filter, backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val storedEntries = MutableStateFlow(
            listOf(
                PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 0), // the hidden voice note
                PlaylistTrackEntity(playlistId = 10L, trackId = 2L, position = 1),
            ),
        )
        val playlistDao = mockk<PlaylistDao> {
            every { playlistTracks(10L) } returns storedEntries
        }
        val repository = PlaylistRepository(playlistDao, library)

        repository.playlistTracks(10L).test {
            assertThat(awaitItem().map { it.id }).containsExactly(2L)

            filter.value = LibraryFilter.NONE
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()

            cancelAndIgnoreRemainingEvents()
        }

        // Nothing was removed or rewritten: the stored membership and order are exactly as they were.
        assertThat(storedEntries.value.map { it.trackId }).containsExactly(1L, 2L).inOrder()
        coVerify(exactly = 0) { playlistDao.removeTrackFromPlaylist(any(), any()) }
        coVerify(exactly = 0) { playlistDao.updatePlaylistTracks(any()) }
        coVerify(exactly = 0) { playlistDao.insertPlaylistTrack(any()) }
    }

    @Test
    fun `playlist track counts still count a stored entry whose track is hidden`() = runTest {
        // A strict mock: if the counts ever went through the library (tracks()), this test would throw.
        val library = mockk<MediaLibraryRepository>()
        val playlistDao = mockk<PlaylistDao> {
            every { playlistTrackCounts() } returns flowOf(listOf(PlaylistTrackCount(playlistId = 10L, trackCount = 2)))
        }
        val repository = PlaylistRepository(playlistDao, library)

        repository.playlistTrackCounts().test {
            // Both stored entries count, including the one the library filter hides.
            assertThat(awaitItem()).containsExactly(10L, 2)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
