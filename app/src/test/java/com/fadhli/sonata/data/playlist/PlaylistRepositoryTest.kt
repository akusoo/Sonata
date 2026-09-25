package com.fadhli.sonata.data.playlist

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.data.db.PlaylistDao
import com.fadhli.sonata.data.db.PlaylistTrackCount
import com.fadhli.sonata.data.db.PlaylistTrackEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [resolveOrderedTracks] is the real logic here — a pure function, so these
 * run with plain fixtures, no MockK needed. A single Turbine-backed test at
 * the bottom covers [PlaylistRepository.playlistTracks]'s `Flow.combine`
 * wiring end to end. The mutation methods are thin DAO pass-throughs not
 * worth testing on their own, except pin/unpin, which pin down what value
 * (now vs. null) reaches the DAO.
 */
class PlaylistRepositoryTest {

    // --- resolveOrderedTracks ---

    @Test
    fun `resolveOrderedTracks resolves entries to tracks in playlist order`() {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val trackC = fakeTrack(3L)
        val entries = listOf(
            PlaylistTrackEntity(playlistId = 10L, trackId = 3L, position = 0),
            PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 1),
            PlaylistTrackEntity(playlistId = 10L, trackId = 2L, position = 2),
        )
        val tracksById = mapOf(1L to trackA, 2L to trackB, 3L to trackC)

        val result = resolveOrderedTracks(entries, tracksById)

        assertThat(result).containsExactly(trackC, trackA, trackB).inOrder()
    }

    @Test
    fun `resolveOrderedTracks drops a track no longer in the library`() {
        val trackA = fakeTrack(1L)
        val entries = listOf(
            PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 0),
            PlaylistTrackEntity(playlistId = 10L, trackId = 99L, position = 1), // deleted from disk
        )
        val tracksById = mapOf(1L to trackA)

        val result = resolveOrderedTracks(entries, tracksById)

        assertThat(result).containsExactly(trackA)
    }

    @Test
    fun `resolveOrderedTracks returns an empty list for an empty playlist`() {
        val result = resolveOrderedTracks(emptyList(), mapOf(1L to fakeTrack(1L)))

        assertThat(result).isEmpty()
    }

    @Test
    fun `resolveOrderedTracks preserves playlist order regardless of the lookup map's iteration order`() {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val trackC = fakeTrack(3L)
        // Built in an order that disagrees with the playlist's own order —
        // LinkedHashMap (what mapOf/associateBy produce) iterates in
        // insertion order, so this would leak through if resolveOrderedTracks
        // ever iterated the map instead of the entry list.
        val tracksById = linkedMapOf(3L to trackC, 1L to trackA, 2L to trackB)
        val entries = listOf(
            PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 0),
            PlaylistTrackEntity(playlistId = 10L, trackId = 2L, position = 1),
            PlaylistTrackEntity(playlistId = 10L, trackId = 3L, position = 2),
        )

        val result = resolveOrderedTracks(entries, tracksById)

        assertThat(result).containsExactly(trackA, trackB, trackC).inOrder()
    }

    @Test
    fun `resolveOrderedTracks returns empty when every referenced track is missing`() {
        val entries = listOf(
            PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 0),
            PlaylistTrackEntity(playlistId = 10L, trackId = 2L, position = 1),
        )

        val result = resolveOrderedTracks(entries, emptyMap())

        assertThat(result).isEmpty()
    }

    // --- playlistTracks() Flow.combine wiring ---

    @Test
    fun `playlistTracks emits the resolved, ordered track list from the combined flows`() = runTest {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val entries = listOf(
            PlaylistTrackEntity(playlistId = 10L, trackId = 2L, position = 0),
            PlaylistTrackEntity(playlistId = 10L, trackId = 1L, position = 1),
        )
        val playlistDao = mockk<PlaylistDao> {
            every { playlistTracks(10L) } returns flowOf(entries)
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(trackA, trackB))
        }
        val repository = PlaylistRepository(playlistDao, mediaLibraryRepository)

        repository.playlistTracks(10L).test {
            assertThat(awaitItem()).containsExactly(trackB, trackA).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- playlistTrackCounts ---

    @Test
    fun `playlistTrackCounts maps the dao rows to a playlist id to count map`() = runTest {
        val playlistDao = mockk<PlaylistDao> {
            every { playlistTrackCounts() } returns flowOf(
                listOf(PlaylistTrackCount(playlistId = 1L, trackCount = 12), PlaylistTrackCount(playlistId = 4L, trackCount = 1)),
            )
        }
        val repository = PlaylistRepository(playlistDao, mockk<MediaLibraryRepository>())

        repository.playlistTrackCounts().test {
            assertThat(awaitItem()).containsExactly(1L, 12, 4L, 1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playlistTrackCounts is an empty map when no playlist has tracks`() = runTest {
        val playlistDao = mockk<PlaylistDao> {
            every { playlistTrackCounts() } returns flowOf(emptyList())
        }
        val repository = PlaylistRepository(playlistDao, mockk<MediaLibraryRepository>())

        repository.playlistTrackCounts().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- pinPlaylist / unpinPlaylist ---

    @Test
    fun `pinPlaylist stamps the playlist with the current time`() = runTest {
        val pinnedAt = slot<Long?>()
        val playlistDao = mockk<PlaylistDao>()
        coEvery { playlistDao.setPlaylistPinnedAt(10L, captureNullable(pinnedAt)) } returns Unit
        val repository = PlaylistRepository(playlistDao, mockk<MediaLibraryRepository>())

        val before = System.currentTimeMillis()
        repository.pinPlaylist(10L)
        val after = System.currentTimeMillis()

        assertThat(pinnedAt.captured).isNotNull()
        assertThat(pinnedAt.captured).isAtLeast(before)
        assertThat(pinnedAt.captured).isAtMost(after)
    }

    @Test
    fun `unpinPlaylist clears the pin`() = runTest {
        val playlistDao = mockk<PlaylistDao>(relaxed = true)
        val repository = PlaylistRepository(playlistDao, mockk<MediaLibraryRepository>())

        repository.unpinPlaylist(10L)

        coVerify(exactly = 1) { playlistDao.setPlaylistPinnedAt(10L, null) }
    }

    private fun fakeTrack(id: Long): Track = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
