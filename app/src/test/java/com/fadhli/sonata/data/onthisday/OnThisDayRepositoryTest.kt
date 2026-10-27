package com.fadhli.sonata.data.onthisday

import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.fadhli.sonata.data.db.ListenDao
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.db.SonataDatabase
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
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [OnThisDayRepository.onThisDay] wires the windows, the listened plays and the live library together. The listened
 * plays come from a real in-memory Room database (Robolectric), so the range query runs as SQL, and the library is
 * mocked at its boundary. The clock is fixed at 27 October 2026, 10:00 in Jakarta, so "a year ago" is 27 October
 * 2025 and the radius is 3 days either side of it (24 to 30 October 2025).
 *
 * Covered: a listen on the day a year ago appears, the edge of the radius appears and one day beyond does not, a
 * listen from this year and a skip do not, a deleted track drops out while its listen row stays, a new listen
 * re-emits the strip, and a listen after the date rolls over re-reads "today". Selection and the date math are covered by the pure tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnThisDayRepositoryTest {

    private lateinit var database: SonataDatabase
    private lateinit var listenDao: ListenDao

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        listenDao = database.listenDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    // --- the date window ---

    @Test
    fun `a listen exactly a year ago appears in the strip`() = runBlocking {
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0))
        val library = library(1L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids() == listOf(1L) }.single().id).isEqualTo(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the radius is 3 days either side, so the 3rd day appears and the 4th day does not`() = runBlocking {
        insertListen(trackId = 1L, at = jakarta(2025, 10, 24, 15, 0)) // 3 days before: inside
        insertListen(trackId = 2L, at = jakarta(2025, 10, 23, 23, 30)) // 4 days before: outside
        insertListen(trackId = 3L, at = jakarta(2025, 10, 30, 22, 0)) // 3 days after: inside
        insertListen(trackId = 4L, at = jakarta(2025, 10, 31, 0, 30)) // 4 days after: outside
        val library = library(1L, 2L, 3L, 4L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids().containsAll(listOf(1L, 3L)) }.ids()).containsExactly(3L, 1L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a listen 5 days off the date does not appear`() = runBlocking {
        insertListen(trackId = 2L, at = jakarta(2025, 10, 22, 15, 0)) // 5 days before
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0)) // control: exactly a year ago
        val library = library(1L, 2L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids().contains(1L) }.ids()).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a listen from this year does not appear, while last year's does`() = runBlocking {
        insertListen(trackId = 2L, at = jakarta(2026, 10, 24, 15, 0)) // 3 days ago, this year
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0)) // control: last year
        val library = library(1L, 2L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids().contains(1L) }.ids()).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listens in every earlier year count together, most listened first`() = runBlocking {
        insertListen(trackId = 1L, at = jakarta(2024, 10, 27, 15, 0))
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0))
        insertListen(trackId = 2L, at = jakarta(2025, 10, 26, 15, 0))
        val library = library(1L, 2L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids().size == 2 }.ids()).containsExactly(1L, 2L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- raw plays and the library ---

    @Test
    fun `a skipped play a year ago does not appear`() = runBlocking {
        insertListen(trackId = 2L, at = jakarta(2025, 10, 27, 15, 0), listenedMs = 5_000L) // skip
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 16, 0)) // control: listened
        val library = library(1L, 2L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids().contains(1L) }.ids()).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a track deleted from the library disappears, and it re-emits without it`() = runBlocking {
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0))
        insertListen(trackId = 2L, at = jakarta(2025, 10, 26, 15, 0))
        val library = MutableStateFlow(listOf(track(1L), track(2L), track(3L)))

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids() == listOf(1L, 2L) }.ids()).containsExactly(1L, 2L).inOrder()

            // Track 1 is deleted from disk: its listen row stays but it no longer shows.
            library.value = listOf(track(2L), track(3L))

            assertThat(awaitMatching { it.ids() == listOf(2L) }.ids()).containsExactly(2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a new listen row re-emits the strip with the new track`() = runBlocking {
        insertListen(trackId = 1L, at = jakarta(2025, 10, 27, 15, 0))
        val library = library(1L, 2L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitMatching { it.ids() == listOf(1L) }.ids()).containsExactly(1L)

            // Same day a year ago, later: the new track is more recent than track 1, so it comes first.
            insertListen(trackId = 2L, at = jakarta(2025, 10, 27, 16, 0))

            assertThat(awaitMatching { it.ids() == listOf(2L, 1L) }.ids()).containsExactly(2L, 1L).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a listen after the date rolls over re-emits using the new day's windows`() = runBlocking {
        // On 27 Oct 2026 the window is 24..30 Oct 2025: track 1 (24 Oct) is inside.
        insertListen(trackId = 1L, at = jakarta(2025, 10, 24, 15, 0))
        val library = library(1L, 3L)
        val clock = MutableClock(NOW)

        onThisDayRepository(library, clock).onThisDay().test {
            assertThat(awaitMatching { it.ids() == listOf(1L) }.ids()).containsExactly(1L)

            // The date rolls over to 28 Oct 2026 (window 25..31 Oct 2025: track 1 falls out, 31 Oct falls in), and a
            // listen is then written. It lands outside the old window, so only a re-read of "today" can show it.
            clock.now = NOW.plus(1, ChronoUnit.DAYS)
            insertListen(trackId = 3L, at = jakarta(2025, 10, 31, 15, 0))

            assertThat(awaitMatching { it.ids() == listOf(3L) }.ids()).containsExactly(3L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with no listens the strip is empty`() = runBlocking {
        val library = library(1L)

        onThisDayRepository(library).onThisDay().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- fixtures and helpers ----------------------------------------------------------------------

    /** Clock fixed at 27 October 2026, 10:00 in Jakarta unless [clock] is given; the library mock serves [library]. */
    private fun onThisDayRepository(
        library: MutableStateFlow<List<Track>>,
        clock: Clock = Clock.fixed(NOW, JAKARTA),
    ): OnThisDayRepository {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { tracks() } returns library
        }
        return OnThisDayRepository(
            listenRepository = ListenRepository(listenDao),
            mediaLibraryRepository = mediaLibraryRepository,
            clock = clock,
            zone = JAKARTA,
            // runBlocking has no test scheduler, and Room emits on its own executor; Unconfined keeps the combine
            // from adding a dispatch hop of its own.
            dispatcher = Dispatchers.Unconfined,
        )
    }

    private fun library(vararg ids: Long): MutableStateFlow<List<Track>> =
        MutableStateFlow(ids.map { track(it) })

    private suspend fun insertListen(trackId: Long, at: Instant, listenedMs: Long = 30_000L) {
        listenDao.insert(
            ListenEntity(
                trackId = trackId,
                startedAt = at.toEpochMilli(),
                listenedMs = listenedMs,
                durationMs = 180_000L,
                source = "QUEUE",
            ),
        )
    }

    /** Takes emissions until one satisfies [predicate]; fails (Turbine timeout) if none ever does. */
    private suspend fun ReceiveTurbine<List<Track>>.awaitMatching(predicate: (List<Track>) -> Boolean): List<Track> {
        var latest = awaitItem()
        while (!predicate(latest)) latest = awaitItem()
        return latest
    }

    private fun List<Track>.ids(): List<Long> = map { it.id }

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
        contentUri = Uri.parse("content://media/external/audio/media/$id"),
        albumArtUri = Uri.parse("content://media/external/audio/albumart/2"),
    )

    /** A clock the test can move; [now] is read on every [instant] call. */
    private class MutableClock(@Volatile var now: Instant) : Clock() {
        override fun getZone(): ZoneId = JAKARTA
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
    }

    private companion object {
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")

        /** Tuesday 27 October 2026, 10:00 in Jakarta. */
        val NOW: Instant = ZonedDateTime.of(2026, 10, 27, 10, 0, 0, 0, JAKARTA).toInstant()

        fun jakarta(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Instant =
            ZonedDateTime.of(year, month, day, hour, minute, 0, 0, JAKARTA).toInstant()
    }
}
