package com.fadhli.sonata.data.listen

import app.cash.turbine.test
import com.fadhli.sonata.data.db.ListenDao
import com.fadhli.sonata.data.db.ListenEntity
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
 * [ListenRepository] is the thin layer over [ListenDao]: it writes raw plays with the source's
 * stored name, and it hides the threshold cap by always passing [ListenRules.LISTENED_CAP_MS] to
 * the listened-only reads. The DAO is mocked at its boundary.
 */
class ListenRepositoryTest {

    @Test
    fun `start writes a zero-listened row with the raw fields and the source's name, and returns its id`() = runTest {
        val written = slot<ListenEntity>()
        val dao = mockk<ListenDao> {
            coEvery { insert(capture(written)) } returns 42L
        }
        val repository = ListenRepository(dao)

        val id = repository.start(trackId = 9L, startedAt = 5_000L, durationMs = 180_000L, source = ListenSource.SMART_SHUFFLE)

        assertThat(id).isEqualTo(42L)
        assertThat(written.captured.trackId).isEqualTo(9L)
        assertThat(written.captured.startedAt).isEqualTo(5_000L)
        assertThat(written.captured.listenedMs).isEqualTo(0L)
        assertThat(written.captured.durationMs).isEqualTo(180_000L)
        assertThat(written.captured.source).isEqualTo("SMART_SHUFFLE")
    }

    @Test
    fun `start keeps an unknown duration as null`() = runTest {
        val written = slot<ListenEntity>()
        val dao = mockk<ListenDao> {
            coEvery { insert(capture(written)) } returns 1L
        }

        ListenRepository(dao).start(trackId = 9L, startedAt = 5_000L, durationMs = null, source = ListenSource.USER)

        assertThat(written.captured.durationMs).isNull()
        assertThat(written.captured.source).isEqualTo("USER")
    }

    @Test
    fun `updateProgress passes the values through to the DAO`() = runTest {
        val dao = mockk<ListenDao>(relaxed = true)

        ListenRepository(dao).updateProgress(id = 42L, listenedMs = 12_000L, durationMs = 40_000L)

        coVerify { dao.updateProgress(42L, 12_000L, 40_000L) }
    }

    @Test
    fun `listenedCount reads the listened-only count with the shared cap`() = runTest {
        val dao = mockk<ListenDao> {
            every { listenedCount(ListenRules.LISTENED_CAP_MS) } returns flowOf(3)
        }

        ListenRepository(dao).listenedCount().test {
            assertThat(awaitItem()).isEqualTo(3)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedPlays reads the listened-only rows with the shared cap`() = runTest {
        val rows = listOf(ListenEntity(id = 2L, trackId = 1L, startedAt = 2_000L, listenedMs = 30_000L, durationMs = null, source = "QUEUE"))
        val dao = mockk<ListenDao> {
            every { allNewestFirst(ListenRules.LISTENED_CAP_MS) } returns flowOf(rows)
        }

        ListenRepository(dao).listenedPlays().test {
            assertThat(awaitItem()).isEqualTo(rows)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedSince reads the listened-only rows from the start with the shared cap`() = runTest {
        val rows = listOf(ListenEntity(id = 3L, trackId = 1L, startedAt = 4_000L, listenedMs = 30_000L, durationMs = null, source = "QUEUE"))
        val dao = mockk<ListenDao> {
            every { listenedSince(4_000L, ListenRules.LISTENED_CAP_MS) } returns flowOf(rows)
        }

        ListenRepository(dao).listenedSince(fromMillis = 4_000L).test {
            assertThat(awaitItem()).isEqualTo(rows)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `listenedTrackIds reads the distinct listened track ids with the shared cap`() = runTest {
        val dao = mockk<ListenDao> {
            every { listenedTrackIds(ListenRules.LISTENED_CAP_MS) } returns flowOf(listOf(1L, 3L))
        }

        ListenRepository(dao).listenedTrackIds().test {
            assertThat(awaitItem()).containsExactly(1L, 3L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `allPlays reads every raw row, skips included`() = runTest {
        val rows = listOf(ListenEntity(id = 1L, trackId = 1L, startedAt = 1_000L, listenedMs = 4_000L, durationMs = null, source = "USER"))
        val dao = mockk<ListenDao> {
            every { allPlaysNewestFirst() } returns flowOf(rows)
        }

        ListenRepository(dao).allPlays().test {
            assertThat(awaitItem()).isEqualTo(rows)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
