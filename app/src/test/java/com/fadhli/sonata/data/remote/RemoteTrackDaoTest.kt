package com.fadhli.sonata.data.remote

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.fadhli.sonata.data.db.RemoteTrackDao
import com.fadhli.sonata.data.db.RemoteTrackEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [RemoteTrackRepository] over the real Room DAO on an in-memory database (i135-a), wired like `SonataApplication`
 * (`inTransaction = database.withTransaction`): the SQL and the transaction are what runs. Proves the page upsert is one
 * transaction and that ids are negative and stable. (The fake-DAO rules live in `RemoteTrackRepositoryTest`.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemoteTrackDaoTest {

    private lateinit var database: SonataDatabase
    private lateinit var dao: RemoteTrackDao

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        dao = database.remoteTrackDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun repository(over: RemoteTrackDao = dao) =
        RemoteTrackRepository(over, inTransaction = { block -> database.withTransaction { block() } })

    @Test
    fun `ids are negative, decreasing, and stable across pages and re-syncs`() = runBlocking<Unit> {
        val repository = repository()
        repository.upsertPage(listOf(song("a"), song("b")), seenAt = 1L)
        repository.upsertPage(listOf(song("c")), seenAt = 1L)
        repository.upsertPage(listOf(song("b", title = "Renamed"), song("a")), seenAt = 2L)

        val rows = dao.allOnce()
        assertThat(rows.associate { it.remoteId to it.id }).isEqualTo(mapOf("a" to -1L, "b" to -2L, "c" to -3L))
        assertThat(rows.all { it.id < 0 }).isTrue()
        assertThat(rows.first { it.remoteId == "b" }.title).isEqualTo("Renamed")
    }

    @Test
    fun `a page that fails half way writes nothing at all`() = runBlocking<Unit> {
        repository().upsertPage(listOf(song("old")), seenAt = 1L)
        var writes = 0
        val failing = object : RemoteTrackDao by dao {
            override suspend fun upsert(row: RemoteTrackEntity) {
                if (++writes == 3) error("disk full")
                dao.upsert(row)
            }
        }

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repository(failing).upsertPage(listOf(song("n1"), song("n2"), song("n3")), seenAt = 2L) }
        }

        // Only the first page survives: the two rows written before the failure were rolled back.
        assertThat(dao.allOnce().map { it.remoteId }).containsExactly("old")
        assertThat(dao.minId()).isEqualTo(-1L)
    }

    @Test
    fun `the artists list and the missing flag round-trip through Room, and nothing is deleted`() = runBlocking<Unit> {
        val repository = repository()
        repository.upsertPage(listOf(song("a").copy(artists = listOf("Daniel Caesar", "H.E.R."))), seenAt = 1L)
        repository.markMissingNotSeenSince(2L)

        val row = dao.allOnce().single()
        assertThat(row.artists).containsExactly("Daniel Caesar", "H.E.R.").inOrder()
        assertThat(row.missing).isTrue()
    }

    private fun song(id: String, title: String = "Song $id") = RemoteSong(id = id, title = title)
}
