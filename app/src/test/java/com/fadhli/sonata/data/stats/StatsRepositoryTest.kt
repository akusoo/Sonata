package com.fadhli.sonata.data.stats

import android.net.Uri
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [StatsRepository.stats] wires the range's listened plays (through [ListenRepository], which hides the cap)
 * and the filtered library into [computeStats]. The range math and the ranking are covered by the pure tests;
 * these cover the Flow wiring: the right range query is asked for, and the output re-emits when a track is
 * deleted from the library or a new listen is inserted. Both repositories are mocked at their boundary, with
 * a fixed clock in Jakarta and a test dispatcher on the test scheduler, so every emission is deterministic.
 */
class StatsRepositoryTest {

    private val listenRepository = mockk<ListenRepository>()
    private val mediaLibraryRepository = mockk<MediaLibraryRepository>()

    @Test
    fun `WEEK asks for the listens since Monday 00 00 and resolves them against the library`() = runTest {
        val listens = listOf(listen(1L, jakarta(2026, 10, 27, 10, 0)))
        every { listenRepository.listenedSince(jakarta(2026, 10, 26).toEpochMilli()) } returns flowOf(listens)
        every { mediaLibraryRepository.tracks() } returns flowOf(listOf(track(1L)))

        statsRepository().stats(StatsRange.WEEK).test {
            val loaded = awaitLoaded()
            assertThat(loaded.listenCount).isEqualTo(1)
            assertThat(loaded.topTracks.map { it.trackId }).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `MONTH asks for the listens since the 1st`() = runTest {
        val listens = listOf(listen(1L, jakarta(2026, 10, 3, 10, 0)))
        every { listenRepository.listenedSince(jakarta(2026, 10, 1).toEpochMilli()) } returns flowOf(listens)
        every { mediaLibraryRepository.tracks() } returns flowOf(listOf(track(1L)))

        statsRepository().stats(StatsRange.MONTH).test {
            assertThat(awaitLoaded().listenCount).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ALL_TIME reads every listened play with no lower bound`() = runTest {
        val listens = listOf(
            listen(1L, jakarta(2025, 3, 3, 12, 0)),
            listen(1L, jakarta(2026, 10, 27, 10, 0)),
        )
        every { listenRepository.listenedPlays() } returns flowOf(listens)
        every { mediaLibraryRepository.tracks() } returns flowOf(listOf(track(1L)))

        statsRepository().stats(StatsRange.ALL_TIME).test {
            assertThat(awaitLoaded().listenCount).isEqualTo(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `stats re-emits without a track once it is deleted from the library`() = runTest {
        val library = MutableStateFlow(listOf(track(1L), track(2L)))
        every { listenRepository.listenedSince(any()) } returns flowOf(
            listOf(listen(1L, jakarta(2026, 10, 26, 10, 0)), listen(2L, jakarta(2026, 10, 27, 10, 0))),
        )
        every { mediaLibraryRepository.tracks() } returns library

        statsRepository().stats(StatsRange.WEEK).test {
            val first = awaitLoaded()
            assertThat(first.listenCount).isEqualTo(2)
            assertThat(first.topTracks.map { it.trackId }).containsExactly(1L, 2L)

            // Track 1 is deleted from disk: its listens stay in the table but no longer count.
            library.value = listOf(track(2L))

            val afterDelete = awaitLoaded()
            assertThat(afterDelete.listenCount).isEqualTo(1)
            assertThat(afterDelete.topTracks.map { it.trackId }).containsExactly(2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `stats re-emits when a new listen is inserted`() = runTest {
        val listens = MutableStateFlow(listOf(listen(1L, jakarta(2026, 10, 27, 10, 0))))
        every { listenRepository.listenedSince(any()) } returns listens
        every { mediaLibraryRepository.tracks() } returns flowOf(listOf(track(1L)))

        statsRepository().stats(StatsRange.WEEK).test {
            assertThat(awaitLoaded().listenCount).isEqualTo(1)

            listens.value = listens.value + listen(1L, jakarta(2026, 10, 28, 9, 0))

            val afterInsert = awaitLoaded()
            assertThat(afterInsert.listenCount).isEqualTo(2)
            assertThat(afterInsert.topTracks.single().listenCount).isEqualTo(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- fixtures and helpers ----------------------------------------------------------------------

    /** The dispatcher shares the test scope's scheduler, so `flowOn` runs on the same virtual clock as Turbine. */
    private fun TestScope.statsRepository(): StatsRepository = StatsRepository(
        listenRepository = listenRepository,
        mediaLibraryRepository = mediaLibraryRepository,
        clock = Clock.fixed(NOW, JAKARTA),
        zone = JAKARTA,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private suspend fun ReceiveTurbine<StatsResult>.awaitLoaded(): StatsResult.Loaded {
        val result = awaitItem()
        assertThat(result).isInstanceOf(StatsResult.Loaded::class.java)
        return result as StatsResult.Loaded
    }

    private fun listen(trackId: Long, at: Instant): ListenEntity = ListenEntity(
        trackId = trackId,
        startedAt = at.toEpochMilli(),
        listenedMs = 30_000L,
        durationMs = 180_000L,
        source = "QUEUE",
    )

    private fun track(id: Long): Track = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )

    private companion object {
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")

        /** Wednesday 28 October 2026, 15:00 in Jakarta. */
        val NOW: Instant = ZonedDateTime.of(2026, 10, 28, 15, 0, 0, 0, JAKARTA).toInstant()

        fun jakarta(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Instant =
            ZonedDateTime.of(year, month, day, hour, minute, 0, 0, JAKARTA).toInstant()
    }
}
