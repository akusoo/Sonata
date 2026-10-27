package com.fadhli.sonata.data.playcount

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.data.db.PlayCountDao
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [PlayCountRepository.mostPlayed] combines the play-count table with the live
 * library through [selectMostPlayed]. The ordering and skip rules are covered
 * by `SelectMostPlayedTest`; these cover the Flow wiring: it re-emits when the
 * library or the counts change, and [PlayCountRepository.recordTap] writes one
 * row stamped with the current time. The DAO and library are mocked at their
 * boundary, per the project's testing conventions.
 */
class PlayCountRepositoryTest {

    @Test
    fun `mostPlayed emits library tracks ordered by play count`() = runTest {
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns flowOf(
                listOf(
                    PlayCountEntity(trackId = 2L, count = 3, lastTappedAt = 1_000L),
                    PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 2_000L),
                ),
            )
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(fakeTrack(1L), fakeTrack(2L)))
        }
        val repository = PlayCountRepository(playCountDao, mediaLibraryRepository)

        repository.mostPlayed().test {
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `mostPlayed emits an empty list when nothing has been tapped yet`() = runTest {
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns flowOf(emptyList())
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(fakeTrack(1L)))
        }
        val repository = PlayCountRepository(playCountDao, mediaLibraryRepository)

        repository.mostPlayed().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `mostPlayed re-emits without a track once it is deleted from the library`() = runTest {
        val library = MutableStateFlow(listOf(fakeTrack(1L), fakeTrack(2L)))
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns flowOf(
                listOf(
                    PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 2_000L),
                    PlayCountEntity(trackId = 2L, count = 3, lastTappedAt = 1_000L),
                ),
            )
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns library
        }
        val repository = PlayCountRepository(playCountDao, mediaLibraryRepository)

        repository.mostPlayed().test {
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()

            // Track 1 is deleted from disk: its count row stays, but it drops out of the row.
            library.value = listOf(fakeTrack(2L))

            assertThat(awaitItem().map { it.id }).containsExactly(2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `mostPlayed re-emits when a new tap changes the order`() = runTest {
        val counts = MutableStateFlow(
            listOf(
                PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 2_000L),
                PlayCountEntity(trackId = 2L, count = 3, lastTappedAt = 1_000L),
            ),
        )
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns counts
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(listOf(fakeTrack(1L), fakeTrack(2L)))
        }
        val repository = PlayCountRepository(playCountDao, mediaLibraryRepository)

        repository.mostPlayed().test {
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()

            counts.value = listOf(
                PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 2_000L),
                PlayCountEntity(trackId = 2L, count = 8, lastTappedAt = 3_000L),
            )

            assertThat(awaitItem().map { it.id }).containsExactly(2L, 1L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- tapCounts (smart shuffle's signal, i67-a) ---

    @Test
    fun `tapCounts maps each counted track id to its tap count`() = runTest {
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns flowOf(
                listOf(
                    PlayCountEntity(trackId = 2L, count = 3, lastTappedAt = 1_000L),
                    PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 2_000L),
                ),
            )
        }
        val repository = PlayCountRepository(playCountDao, mockk<MediaLibraryRepository>())

        repository.tapCounts().test {
            assertThat(awaitItem()).isEqualTo(mapOf(2L to 3, 1L to 7))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `tapCounts is empty before anything is tapped and re-emits on a new tap`() = runTest {
        val counts = MutableStateFlow(emptyList<PlayCountEntity>())
        val playCountDao = mockk<PlayCountDao> { every { all() } returns counts }
        val repository = PlayCountRepository(playCountDao, mockk<MediaLibraryRepository>())

        repository.tapCounts().test {
            assertThat(awaitItem()).isEmpty()

            counts.value = listOf(PlayCountEntity(trackId = 5L, count = 1, lastTappedAt = 3_000L))

            assertThat(awaitItem()).isEqualTo(mapOf(5L to 1))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- recordTap ---

    @Test
    fun `recordTap writes one tap for the track stamped with the current time`() = runTest {
        val playCountDao = mockk<PlayCountDao>()
        coEvery { playCountDao.recordTap(any(), any()) } just Runs
        val mediaLibraryRepository = mockk<MediaLibraryRepository>()
        val repository = PlayCountRepository(playCountDao, mediaLibraryRepository)

        val before = System.currentTimeMillis()
        repository.recordTap(7L)
        val after = System.currentTimeMillis()

        coVerify(exactly = 1) {
            playCountDao.recordTap(7L, match<Long> { it in before..after })
        }
    }

    // --- mostPlayed(limit) (i53-a: the "most played" collection page) ---

    @Test
    fun `MOST_PLAYED_PAGE_LIMIT is 100`() {
        assertThat(MOST_PLAYED_PAGE_LIMIT).isEqualTo(100)
    }

    @Test
    fun `mostPlayed with the page limit returns up to MOST_PLAYED_PAGE_LIMIT tracks`() = runTest {
        // 150 counted tracks with count = id, so the page is ids 150 down to 51.
        val repository = repositoryWith(
            counts = (1L..150L).map { PlayCountEntity(trackId = it, count = it.toInt(), lastTappedAt = 0L) },
            tracks = (1L..150L).map { fakeTrack(it) },
        )

        repository.mostPlayed(MOST_PLAYED_PAGE_LIMIT).test {
            val ids = awaitItem().map { it.id }
            assertThat(ids).hasSize(100)
            assertThat(ids).isEqualTo((150L downTo 51L).toList())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `mostPlayed without an argument still returns the strip's MOST_PLAYED_LIMIT of 10`() = runTest {
        val repository = repositoryWith(
            counts = (1L..150L).map { PlayCountEntity(trackId = it, count = it.toInt(), lastTappedAt = 0L) },
            tracks = (1L..150L).map { fakeTrack(it) },
        )

        repository.mostPlayed().test {
            val ids = awaitItem().map { it.id }
            assertThat(ids).hasSize(MOST_PLAYED_LIMIT)
            assertThat(ids).isEqualTo((150L downTo 141L).toList())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `mostPlayed page skips a deleted track before applying the limit`() = runTest {
        // Track 99 is the most tapped but its file is gone: a page of two is the two highest that still exist.
        val repository = repositoryWith(
            counts = listOf(
                PlayCountEntity(trackId = 99L, count = 100, lastTappedAt = 1L),
                PlayCountEntity(trackId = 1L, count = 5, lastTappedAt = 1L),
                PlayCountEntity(trackId = 2L, count = 4, lastTappedAt = 1L),
                PlayCountEntity(trackId = 3L, count = 3, lastTappedAt = 1L),
            ),
            tracks = listOf(fakeTrack(1L), fakeTrack(2L), fakeTrack(3L)),
        )

        repository.mostPlayed(limit = 2).test {
            assertThat(awaitItem().map { it.id }).containsExactly(1L, 2L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- fixtures ---

    private fun repositoryWith(counts: List<PlayCountEntity>, tracks: List<Track>): PlayCountRepository {
        val playCountDao = mockk<PlayCountDao> {
            every { all() } returns flowOf(counts)
        }
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(tracks)
        }
        return PlayCountRepository(playCountDao, mediaLibraryRepository)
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
