package com.fadhli.sonata.data.listen

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.fadhli.sonata.data.db.ListenDao
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [ListenDao] against a real in-memory Room database (Robolectric), so the SQL is what runs.
 *
 * The listened-only reads apply the threshold in SQL with the cap passed in. The boundary table
 * pins the same cases as [ListenRulesTest] and asserts that the SQL and [ListenRules] agree on every
 * one of them. The raw read ([ListenDao.allPlaysNewestFirst]) keeps skips.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ListenDaoTest {

    private lateinit var database: SonataDatabase
    private lateinit var dao: ListenDao

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        dao = database.listenDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    // --- insert and updateProgress ---------------------------------------------------------------

    @Test
    fun `insert returns a row id and stores every raw column`() = runBlocking {
        val id = dao.insert(
            ListenEntity(trackId = 9L, startedAt = 5_000L, listenedMs = 12_000L, durationMs = null, source = "SMART_SHUFFLE"),
        )

        assertThat(id).isGreaterThan(0L)
        dao.allPlaysNewestFirst().test {
            assertThat(awaitItem()).containsExactly(
                ListenEntity(id = id, trackId = 9L, startedAt = 5_000L, listenedMs = 12_000L, durationMs = null, source = "SMART_SHUFFLE"),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `updateProgress rewrites listenedMs and durationMs of that row`() = runBlocking {
        val id = dao.insert(ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 5_000L, durationMs = null, source = "QUEUE"))

        dao.updateProgress(id, listenedMs = 45_000L, durationMs = 180_000L)

        dao.allPlaysNewestFirst().test {
            assertThat(awaitItem()).containsExactly(
                ListenEntity(id = id, trackId = 1L, startedAt = 1_000L, listenedMs = 45_000L, durationMs = 180_000L, source = "QUEUE"),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a duration learned after the start re-derives the listened status live`() = runBlocking {
        // Unknown duration: the 30 s cap applies, so 25 s is still a skip.
        val id = dao.insert(ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 25_000L, durationMs = null, source = "QUEUE"))

        dao.listenedCount(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEqualTo(0)

            // 40 s track: half is 20 s, so the same 25 s is now a listen.
            dao.updateProgress(id, listenedMs = 25_000L, durationMs = 40_000L)

            assertThat(awaitItem()).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- SQL and Kotlin agree on the boundaries ----------------------------------------------------

    @Test
    fun `the listened-only reads agree with ListenRules at every boundary`() = runBlocking {
        BOUNDARIES.forEachIndexed { index, boundary ->
            dao.insert(
                ListenEntity(
                    trackId = index + 1L,
                    startedAt = 1_000L,
                    listenedMs = boundary.listenedMs,
                    durationMs = boundary.durationMs,
                    source = "QUEUE",
                ),
            )
        }

        // The Kotlin rule itself, as the expected truth, for each boundary.
        BOUNDARIES.forEach { boundary ->
            assertWithMessage(boundary.label)
                .that(ListenRules.isListened(boundary.listenedMs, boundary.durationMs))
                .isEqualTo(boundary.listened)
        }

        val listenedByRows = listenedTrackIdsFromDao()
        val listenedByIds = listenedIdsFromAllNewestFirst()
        BOUNDARIES.forEachIndexed { index, boundary ->
            val trackId = index + 1L
            assertWithMessage("allNewestFirst: ${boundary.label}")
                .that(trackId in listenedByIds)
                .isEqualTo(boundary.listened)
            assertWithMessage("listenedTrackIds: ${boundary.label}")
                .that(trackId in listenedByRows)
                .isEqualTo(boundary.listened)
        }
    }

    @Test
    fun `the cap comes from the caller, so a lower cap admits a play the shared cap skips`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 10_000L, durationMs = null, source = "QUEUE"))

        dao.listenedCount(capMs = 10_000L).test {
            assertThat(awaitItem()).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
        dao.listenedCount(capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- listened-only reads -----------------------------------------------------------------------

    @Test
    fun `allNewestFirst returns listened plays only, newest first by startedAt then id`() = runBlocking {
        val oldest = dao.insert(listened(startedAt = 1_000L))
        val middle = dao.insert(listened(startedAt = 2_000L))
        val tieEarlierId = dao.insert(listened(startedAt = 3_000L))
        val tieLaterId = dao.insert(listened(startedAt = 3_000L))

        dao.allNewestFirst(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.id })
                .containsExactly(tieLaterId, tieEarlierId, middle, oldest)
                .inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `allNewestFirst leaves skips out and allPlaysNewestFirst keeps them`() = runBlocking {
        val listenedId = dao.insert(listened(trackId = 1L, startedAt = 1_000L))
        val skipId = dao.insert(ListenEntity(trackId = 2L, startedAt = 2_000L, listenedMs = 5_000L, durationMs = 180_000L, source = "USER"))

        dao.allNewestFirst(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.id }).containsExactly(listenedId)
            cancelAndIgnoreRemainingEvents()
        }
        dao.allPlaysNewestFirst().test {
            assertThat(awaitItem().map { it.id }).containsExactly(skipId, listenedId).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedTrackIds is distinct and leaves out a track that was only ever skipped`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 1_000L))
        dao.insert(listened(trackId = 1L, startedAt = 2_000L))
        dao.insert(ListenEntity(trackId = 2L, startedAt = 3_000L, listenedMs = 4_000L, durationMs = 180_000L, source = "QUEUE"))
        dao.insert(listened(trackId = 3L, startedAt = 4_000L))

        dao.listenedTrackIds(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).containsExactly(1L, 3L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedTrackIds re-emits when a listen lands for a track heard for the first time`() = runBlocking {
        // The never played collection (i53-b) depends on this: a new listen removes its track from the list.
        dao.insert(listened(trackId = 1L, startedAt = 1_000L))

        dao.listenedTrackIds(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).containsExactly(1L)

            dao.insert(listened(trackId = 2L, startedAt = 2_000L))

            assertThat(awaitItem()).containsExactly(1L, 2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedCount counts listened rows only`() = runBlocking {
        dao.insert(listened(startedAt = 1_000L))
        dao.insert(listened(startedAt = 2_000L))
        dao.insert(ListenEntity(trackId = 2L, startedAt = 3_000L, listenedMs = 4_000L, durationMs = 180_000L, source = "QUEUE"))

        dao.listenedCount(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEqualTo(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedCount is zero on an empty table`() = runBlocking {
        dao.listenedCount(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- listenedSince (the statistics range read) ------------------------------------------------

    @Test
    fun `listenedSince includes a listen starting exactly at the start and leaves out the one before it`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 999L))
        dao.insert(listened(trackId = 2L, startedAt = 1_000L))
        dao.insert(listened(trackId = 3L, startedAt = 1_001L))

        dao.listenedSince(fromMillis = 1_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.startedAt }).containsExactly(1_000L, 1_001L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedSince leaves out skipped plays inside the range`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 2_000L))
        dao.insert(ListenEntity(trackId = 2L, startedAt = 3_000L, listenedMs = 5_000L, durationMs = 180_000L, source = "USER"))

        dao.listenedSince(fromMillis = 1_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedSince agrees with ListenRules at every boundary`() = runBlocking {
        BOUNDARIES.forEachIndexed { index, boundary ->
            dao.insert(
                ListenEntity(
                    trackId = index + 1L,
                    startedAt = 5_000L,
                    listenedMs = boundary.listenedMs,
                    durationMs = boundary.durationMs,
                    source = "QUEUE",
                ),
            )
        }

        val listenedTrackIds = listenedSinceTrackIds(fromMillis = 1_000L)
        BOUNDARIES.forEachIndexed { index, boundary ->
            assertWithMessage("listenedSince: ${boundary.label}")
                .that((index + 1L) in listenedTrackIds)
                .isEqualTo(ListenRules.isListened(boundary.listenedMs, boundary.durationMs))
        }
    }

    @Test
    fun `listenedSince takes the cap from the caller`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 2_000L, listenedMs = 10_000L, durationMs = null, source = "QUEUE"))

        dao.listenedSince(fromMillis = 1_000L, capMs = 10_000L).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
        dao.listenedSince(fromMillis = 1_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedSince re-emits when a listen lands inside the range`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 2_000L))

        dao.listenedSince(fromMillis = 1_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)

            dao.insert(listened(trackId = 2L, startedAt = 3_000L))

            assertThat(awaitItem().map { it.trackId }).containsExactly(1L, 2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- earliestListenedStartedAt (the "on this day" window anchor, i57) -------------------------

    @Test
    fun `earliestListenedStartedAt is null on an empty table`() = runBlocking {
        dao.earliestListenedStartedAt(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `earliestListenedStartedAt is the oldest listened play and ignores an older skip`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 500L, listenedMs = 5_000L, durationMs = 180_000L, source = "QUEUE"))
        dao.insert(listened(trackId = 2L, startedAt = 2_000L))
        dao.insert(listened(trackId = 3L, startedAt = 1_000L))

        dao.earliestListenedStartedAt(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEqualTo(1_000L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `earliestListenedStartedAt is null when every play is a skip`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 500L, listenedMs = 5_000L, durationMs = 180_000L, source = "QUEUE"))

        dao.earliestListenedStartedAt(ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `earliestListenedStartedAt takes the cap from the caller`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 10_000L, durationMs = null, source = "QUEUE"))

        dao.earliestListenedStartedAt(capMs = 10_000L).test {
            assertThat(awaitItem()).isEqualTo(1_000L)
            cancelAndIgnoreRemainingEvents()
        }
        dao.earliestListenedStartedAt(capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- listenedBetween (the "on this day" range read, closed on both ends, i57) -----------------

    @Test
    fun `listenedBetween includes a listen at either end of the range`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 999L))
        dao.insert(listened(trackId = 2L, startedAt = 1_000L))
        dao.insert(listened(trackId = 3L, startedAt = 2_000L))
        dao.insert(listened(trackId = 4L, startedAt = 2_001L))

        dao.listenedBetween(fromMillis = 1_000L, toMillis = 2_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(2L, 3L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedBetween leaves out skipped plays inside the range`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 1_500L))
        dao.insert(ListenEntity(trackId = 2L, startedAt = 1_600L, listenedMs = 5_000L, durationMs = 180_000L, source = "USER"))

        dao.listenedBetween(fromMillis = 1_000L, toMillis = 2_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedBetween takes the cap from the caller`() = runBlocking {
        dao.insert(ListenEntity(trackId = 1L, startedAt = 1_500L, listenedMs = 10_000L, durationMs = null, source = "QUEUE"))

        dao.listenedBetween(fromMillis = 1_000L, toMillis = 2_000L, capMs = 10_000L).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
        dao.listenedBetween(fromMillis = 1_000L, toMillis = 2_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedBetween re-emits when a listen lands inside the range`() = runBlocking {
        dao.insert(listened(trackId = 1L, startedAt = 1_500L))

        dao.listenedBetween(fromMillis = 1_000L, toMillis = 2_000L, capMs = ListenRules.LISTENED_CAP_MS).test {
            assertThat(awaitItem().map { it.trackId }).containsExactly(1L)

            dao.insert(listened(trackId = 2L, startedAt = 1_700L))

            assertThat(awaitItem().map { it.trackId }).containsExactly(1L, 2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- helpers -----------------------------------------------------------------------------------

    private fun listened(trackId: Long = 1L, startedAt: Long) =
        ListenEntity(trackId = trackId, startedAt = startedAt, listenedMs = 30_000L, durationMs = null, source = "QUEUE")

    private suspend fun listenedTrackIdsFromDao(): Set<Long> {
        var ids: Set<Long> = emptySet()
        dao.listenedTrackIds(ListenRules.LISTENED_CAP_MS).test {
            ids = awaitItem().toSet()
            cancelAndIgnoreRemainingEvents()
        }
        return ids
    }

    private suspend fun listenedIdsFromAllNewestFirst(): Set<Long> {
        var ids: Set<Long> = emptySet()
        dao.allNewestFirst(ListenRules.LISTENED_CAP_MS).test {
            ids = awaitItem().map { it.trackId }.toSet()
            cancelAndIgnoreRemainingEvents()
        }
        return ids
    }

    private suspend fun listenedSinceTrackIds(fromMillis: Long): Set<Long> {
        var ids: Set<Long> = emptySet()
        dao.listenedSince(fromMillis, ListenRules.LISTENED_CAP_MS).test {
            ids = awaitItem().map { it.trackId }.toSet()
            cancelAndIgnoreRemainingEvents()
        }
        return ids
    }

    /** One play per row, with the expected listened verdict from the spec. Track ids are 1-based indices. */
    private data class Boundary(
        val label: String,
        val listenedMs: Long,
        val durationMs: Long?,
        val listened: Boolean,
    )

    private companion object {
        val BOUNDARIES = listOf(
            Boundary("unknown duration, one ms below the cap", 29_999L, null, listened = false),
            Boundary("unknown duration, exactly the cap", 30_000L, null, listened = true),
            Boundary("zero duration, one ms below the cap", 29_999L, 0L, listened = false),
            Boundary("zero duration, exactly the cap", 30_000L, 0L, listened = true),
            Boundary("10 s track, one ms below half", 4_999L, 10_000L, listened = false),
            Boundary("10 s track, exactly half (5 s)", 5_000L, 10_000L, listened = true),
            Boundary("40 s track, one ms below half", 19_999L, 40_000L, listened = false),
            Boundary("40 s track, exactly half (20 s)", 20_000L, 40_000L, listened = true),
            Boundary("41001 ms track, below floor(half)", 20_499L, 41_001L, listened = false),
            Boundary("41001 ms track, exactly floor(half)", 20_500L, 41_001L, listened = true),
            Boundary("60 s track, one ms below the cap (half equals cap)", 29_999L, 60_000L, listened = false),
            Boundary("60 s track, exactly the cap (half equals cap)", 30_000L, 60_000L, listened = true),
            Boundary("180 s track, one ms below the cap", 29_999L, 180_000L, listened = false),
            Boundary("180 s track, exactly the cap", 30_000L, 180_000L, listened = true),
            Boundary("skipped at 0 ms on a long track", 0L, 180_000L, listened = false),
        )
    }
}
