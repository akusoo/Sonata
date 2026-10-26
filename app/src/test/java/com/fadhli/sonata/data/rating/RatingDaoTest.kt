package com.fadhli.sonata.data.rating

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.fadhli.sonata.data.db.RatingDao
import com.fadhli.sonata.data.db.RatingEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.db.ratingDao
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [RatingDao] against a real in-memory Room database (Robolectric), so the SQL is what runs.
 *
 * Lives in this package, not `data/db`, next to the rating feature it serves (the
 * same placement as `ListenDaoTest`). The `ratingDao()` import is the temporary stub in
 * `data/db/RatingDao.kt`; the implementer removes it along with that stub.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RatingDaoTest {

    private lateinit var database: SonataDatabase
    private lateinit var dao: RatingDao

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        dao = database.ratingDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    // --- upsert --------------------------------------------------------------------------------

    @Test
    fun `upsert inserts a new row`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 1L, rating = 4, updatedAt = 100L))

        dao.all().test {
            assertThat(awaitItem()).containsExactly(RatingEntity(trackId = 1L, rating = 4, updatedAt = 100L))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `upsert on an existing track replaces its rating and updatedAt, keeping one row`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 1L, rating = 3, updatedAt = 100L))

        dao.upsert(RatingEntity(trackId = 1L, rating = 5, updatedAt = 200L))

        dao.all().test {
            assertThat(awaitItem()).containsExactly(RatingEntity(trackId = 1L, rating = 5, updatedAt = 200L))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `upsert on one track leaves the other tracks' ratings alone`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L))
        dao.upsert(RatingEntity(trackId = 2L, rating = 4, updatedAt = 110L))

        dao.upsert(RatingEntity(trackId = 1L, rating = 1, updatedAt = 300L))

        dao.all().test {
            assertThat(awaitItem()).containsExactly(
                RatingEntity(trackId = 1L, rating = 1, updatedAt = 300L),
                RatingEntity(trackId = 2L, rating = 4, updatedAt = 110L),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- deleteRating --------------------------------------------------------------------------

    @Test
    fun `deleteRating clears only that track`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L))
        dao.upsert(RatingEntity(trackId = 2L, rating = 4, updatedAt = 110L))

        dao.deleteRating(1L)

        dao.all().test {
            assertThat(awaitItem()).containsExactly(RatingEntity(trackId = 2L, rating = 4, updatedAt = 110L))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteRating on an unrated track is a no-op`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L))

        dao.deleteRating(99L)

        dao.all().test {
            assertThat(awaitItem()).containsExactly(RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- ratingFor -----------------------------------------------------------------------------

    @Test
    fun `ratingFor emits null for an unrated track, then the rating, then null after delete`() = runBlocking {
        dao.ratingFor(1L).test {
            assertThat(awaitItem()).isNull()

            dao.upsert(RatingEntity(trackId = 1L, rating = 3, updatedAt = 100L))
            assertThat(awaitItem()).isEqualTo(3)

            dao.deleteRating(1L)
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ratingFor ignores other tracks' ratings`() = runBlocking {
        dao.upsert(RatingEntity(trackId = 2L, rating = 5, updatedAt = 100L))

        dao.ratingFor(1L).test {
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- all -----------------------------------------------------------------------------------

    @Test
    fun `all is empty on an empty table`() = runBlocking {
        dao.all().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `all re-emits as ratings are added`() = runBlocking {
        dao.all().test {
            assertThat(awaitItem()).isEmpty()

            dao.upsert(RatingEntity(trackId = 1L, rating = 1, updatedAt = 100L))
            assertThat(awaitItem()).containsExactly(RatingEntity(trackId = 1L, rating = 1, updatedAt = 100L))

            dao.upsert(RatingEntity(trackId = 2L, rating = 5, updatedAt = 200L))
            assertThat(awaitItem()).containsExactly(
                RatingEntity(trackId = 1L, rating = 1, updatedAt = 100L),
                RatingEntity(trackId = 2L, rating = 5, updatedAt = 200L),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }
}
