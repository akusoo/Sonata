package com.fadhli.sonata.data.favorites

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.data.db.FavoriteDao
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [resolveFavoriteTracks] is the real logic here — a pure function, so these
 * run with plain fixtures, no MockK needed. A single Turbine-backed test at
 * the bottom covers [FavoriteRepository.favorites]'s `Flow.combine` wiring
 * end to end; [FavoriteRepository.isFavorite]/[FavoriteRepository.toggleFavorite]
 * are thin DAO pass-throughs not worth testing on their own (per
 * `docs/CONVENTIONS.md`/the task brief), matching `PlaylistRepositoryTest`'s
 * precedent.
 */
class FavoriteRepositoryTest {

    // --- resolveFavoriteTracks ---

    @Test
    fun `resolveFavoriteTracks resolves ids to tracks in liked order`() {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val trackC = fakeTrack(3L)
        // Most-recently-liked first, as favoriteTrackIds() orders by addedAt DESC.
        val trackIds = listOf(3L, 1L, 2L)
        val tracksById = mapOf(1L to trackA, 2L to trackB, 3L to trackC)

        val result = resolveFavoriteTracks(trackIds, tracksById)

        assertThat(result).containsExactly(trackC, trackA, trackB).inOrder()
    }

    @Test
    fun `resolveFavoriteTracks drops a track no longer in the library`() {
        val trackA = fakeTrack(1L)
        val trackIds = listOf(1L, 99L) // 99L deleted from disk
        val tracksById = mapOf(1L to trackA)

        val result = resolveFavoriteTracks(trackIds, tracksById)

        assertThat(result).containsExactly(trackA)
    }

    @Test
    fun `resolveFavoriteTracks returns an empty list for no favorites`() {
        val result = resolveFavoriteTracks(emptyList(), mapOf(1L to fakeTrack(1L)))

        assertThat(result).isEmpty()
    }

    @Test
    fun `resolveFavoriteTracks preserves liked order regardless of the lookup map's iteration order`() {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val trackC = fakeTrack(3L)
        // Built in an order that disagrees with the favorited-id order —
        // LinkedHashMap (what mapOf/associateBy produce) iterates in
        // insertion order, so this would leak through if resolveFavoriteTracks
        // ever iterated the map instead of the id list.
        val tracksById = linkedMapOf(3L to trackC, 1L to trackA, 2L to trackB)
        val trackIds = listOf(1L, 2L, 3L)

        val result = resolveFavoriteTracks(trackIds, tracksById)

        assertThat(result).containsExactly(trackA, trackB, trackC).inOrder()
    }

    @Test
    fun `resolveFavoriteTracks returns empty when every referenced track is missing`() {
        val trackIds = listOf(1L, 2L)

        val result = resolveFavoriteTracks(trackIds, emptyMap())

        assertThat(result).isEmpty()
    }

    // --- favorites() Flow.combine wiring ---

    @Test
    fun `favorites emits the resolved, ordered track list from the combined flows`() = runTest {
        val trackA = fakeTrack(1L)
        val trackB = fakeTrack(2L)
        val favoriteDao = mockk<FavoriteDao> {
            every { favoriteTrackIds() } returns flowOf(listOf(2L, 1L))
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(trackA, trackB))
        }
        val repository = FavoriteRepository(favoriteDao, mediaLibraryRepository)

        repository.favorites().test {
            assertThat(awaitItem()).containsExactly(trackB, trackA).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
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
