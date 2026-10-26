package com.fadhli.sonata.data.rating

import app.cash.turbine.test
import com.fadhli.sonata.data.db.RatingDao
import com.fadhli.sonata.data.db.RatingEntity
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.fail
import org.junit.Test

/**
 * [RatingRepository] over a mocked [RatingDao] (the DAO is the boundary; the SQL is in
 * `RatingDaoTest`). The clock is injected, so `updatedAt` is exact.
 *
 * The current rating is read with `ratingFor(trackId).first()`: it is the only read
 * the spec gives the DAO, so the tests stub that flow and nothing else.
 */
class RatingRepositoryTest {

    private var now = 1_000L
    private val ratingDao = mockk<RatingDao>()
    private val repository = RatingRepository(ratingDao, clock = { now })

    // --- rating(trackId) and ratings(): the flows pass through -------------------------------

    @Test
    fun `rating emits null while unrated, then the value, then null again after a clear`() = runTest {
        val current = MutableStateFlow<Int?>(null)
        every { ratingDao.ratingFor(7L) } returns current

        repository.rating(7L).test {
            assertThat(awaitItem()).isNull()

            current.value = 4
            assertThat(awaitItem()).isEqualTo(4)

            current.value = null
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ratings maps every stored row to trackId to rating`() = runTest {
        every { ratingDao.all() } returns flowOf(
            listOf(RatingEntity(trackId = 1L, rating = 4, updatedAt = 10L), RatingEntity(trackId = 2L, rating = 5, updatedAt = 20L)),
        )

        repository.ratings().test {
            assertThat(awaitItem()).isEqualTo(mapOf(1L to 4, 2L to 5))
            awaitComplete()
        }
    }

    @Test
    fun `ratings is an empty map on an empty table`() = runTest {
        every { ratingDao.all() } returns flowOf(emptyList())

        repository.ratings().test {
            assertThat(awaitItem()).isEmpty()
            awaitComplete()
        }
    }

    @Test
    fun `ratings re-emits when a rating changes underneath it`() = runTest {
        val rows = MutableStateFlow<List<RatingEntity>>(emptyList())
        every { ratingDao.all() } returns rows

        repository.ratings().test {
            assertThat(awaitItem()).isEmpty()

            rows.value = listOf(RatingEntity(trackId = 3L, rating = 2, updatedAt = 30L))
            assertThat(awaitItem()).containsExactly(3L, 2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- onStarTapped: the toggle rule, written through the DAO ----------------------------

    @Test
    fun `tapping a star on an unrated track upserts that star stamped with the clock`() = runTest {
        every { ratingDao.ratingFor(7L) } returns flowOf(null)
        coEvery { ratingDao.upsert(any()) } just Runs

        repository.onStarTapped(trackId = 7L, star = 3)

        coVerify(exactly = 1) { ratingDao.upsert(RatingEntity(trackId = 7L, rating = 3, updatedAt = 1_000L)) }
        coVerify(exactly = 0) { ratingDao.deleteRating(any()) }
    }

    @Test
    fun `tapping a different star replaces the rating and restamps updatedAt from the clock`() = runTest {
        every { ratingDao.ratingFor(7L) } returns flowOf(3)
        coEvery { ratingDao.upsert(any()) } just Runs
        now = 2_000L

        repository.onStarTapped(trackId = 7L, star = 5)

        coVerify(exactly = 1) { ratingDao.upsert(RatingEntity(trackId = 7L, rating = 5, updatedAt = 2_000L)) }
        coVerify(exactly = 0) { ratingDao.deleteRating(any()) }
    }

    @Test
    fun `tapping the current star deletes the row instead of upserting`() = runTest {
        every { ratingDao.ratingFor(7L) } returns flowOf(3)
        coEvery { ratingDao.deleteRating(any()) } just Runs

        repository.onStarTapped(trackId = 7L, star = 3)

        coVerify(exactly = 1) { ratingDao.deleteRating(7L) }
        coVerify(exactly = 0) { ratingDao.upsert(any()) }
    }

    @Test
    fun `tapping five on a five-star track clears it too`() = runTest {
        every { ratingDao.ratingFor(9L) } returns flowOf(5)
        coEvery { ratingDao.deleteRating(any()) } just Runs

        repository.onStarTapped(trackId = 9L, star = 5)

        coVerify(exactly = 1) { ratingDao.deleteRating(9L) }
        coVerify(exactly = 0) { ratingDao.upsert(any()) }
    }

    @Test
    fun `an out-of-range star is rejected before any DAO call`() = runTest {
        // No stubs on the strict mock: if the repository touches the DAO first, the call fails with a MockK error, not IAE.
        listOf(0, 6, -1).forEach { star ->
            try {
                repository.onStarTapped(trackId = 7L, star = star)
                fail("star $star should be rejected")
            } catch (expected: IllegalArgumentException) {
                // Rejected, as the contract says.
            }
        }

        coVerify(exactly = 0) { ratingDao.upsert(any()) }
        coVerify(exactly = 0) { ratingDao.deleteRating(any()) }
    }
}
