package com.fadhli.sonata.data.playlist

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.fadhli.sonata.data.db.PlaylistDao
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.db.PlaylistTrackEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.m3u.m3uTrack
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The i55-a [PlaylistRepository] additions on a real in-memory Room database (Robolectric), so the
 * `@Transaction` DAO methods run as SQL. The library is mocked at its boundary; `allTracks()` and `tracks()`
 * are stubbed separately so the export test can tell which one the repository reads.
 *
 * Not covered on the JVM: a real failure part-way through a replace (the transaction rollback). The
 * single-`@Transaction` shape is what guarantees that, and it is checked by reading the code, not by a test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaylistRepositoryImportTest {

    private lateinit var database: SonataDatabase
    private lateinit var dao: PlaylistDao
    private val mediaLibraryRepository = mockk<MediaLibraryRepository>()
    private lateinit var repository: PlaylistRepository

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        dao = database.playlistDao()
        repository = PlaylistRepository(dao, mediaLibraryRepository)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    // ---- importPlaylist

    @Test
    fun `importPlaylist creates the playlist with its tracks in the given order at positions 0 to n-1`() = runBlocking {
        val playlistId = repository.importPlaylist("Road Trip", listOf(30L, 10L, 20L))

        dao.playlistTracks(playlistId).test {
            assertThat(awaitItem()).containsExactly(
                PlaylistTrackEntity(playlistId, 30L, 0),
                PlaylistTrackEntity(playlistId, 10L, 1),
                PlaylistTrackEntity(playlistId, 20L, 2),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importPlaylist names the new row and returns its id`() = runBlocking {
        val existing = repository.createPlaylist("Existing")

        val imported = repository.importPlaylist("Road Trip", listOf(1L))

        assertThat(imported).isNotEqualTo(existing)
        assertThat(playlistRow(imported).name).isEqualTo("Road Trip")
    }

    @Test
    fun `importPlaylist leaves an existing playlist and its tracks untouched`() = runBlocking {
        val other = repository.createPlaylist("Other")
        repository.addTrackToPlaylist(other, 5L)

        repository.importPlaylist("Road Trip", listOf(1L, 2L))

        dao.playlistTracks(other).test {
            assertThat(awaitItem()).containsExactly(PlaylistTrackEntity(other, 5L, 0))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importPlaylist with an empty list creates an empty playlist`() = runBlocking {
        val id = repository.importPlaylist("Empty", emptyList())

        assertThat(playlistRow(id).name).isEqualTo("Empty")
        dao.playlistTracks(id).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---- replacePlaylistTracks

    @Test
    fun `replacePlaylistTracks keeps the playlist's name, pin and creation time`() = runBlocking {
        val id = repository.importPlaylist("Road Trip", listOf(1L, 2L))
        repository.pinPlaylist(id)
        val before = playlistRow(id)

        repository.replacePlaylistTracks(id, listOf(3L, 4L, 5L))

        val after = playlistRow(id)
        assertThat(after.name).isEqualTo("Road Trip")
        assertThat(before.pinnedAt).isNotNull()
        assertThat(after.pinnedAt).isEqualTo(before.pinnedAt)
        assertThat(after.createdAt).isEqualTo(before.createdAt)
    }

    @Test
    fun `replacePlaylistTracks swaps in the new tracks in order and drops the old rows`() = runBlocking {
        val id = repository.importPlaylist("Mix", listOf(1L, 2L, 3L))

        repository.replacePlaylistTracks(id, listOf(9L, 8L))

        dao.playlistTracks(id).test {
            assertThat(awaitItem()).containsExactly(
                PlaylistTrackEntity(id, 9L, 0),
                PlaylistTrackEntity(id, 8L, 1),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replacePlaylistTracks with an empty list empties the playlist but keeps the row`() = runBlocking {
        val id = repository.importPlaylist("Mix", listOf(1L, 2L))

        repository.replacePlaylistTracks(id, emptyList())

        assertThat(playlistRow(id).name).isEqualTo("Mix")
        dao.playlistTracks(id).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replacePlaylistTracks leaves other playlists untouched`() = runBlocking {
        val replaced = repository.importPlaylist("A", listOf(1L, 2L))
        val untouched = repository.importPlaylist("B", listOf(5L, 6L))

        repository.replacePlaylistTracks(replaced, listOf(7L))

        dao.playlistTracks(untouched).test {
            assertThat(awaitItem()).containsExactly(
                PlaylistTrackEntity(untouched, 5L, 0),
                PlaylistTrackEntity(untouched, 6L, 1),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---- playlistByName

    @Test
    fun `playlistByName matches case-insensitively and ignores surrounding whitespace`() = runBlocking {
        val id = repository.createPlaylist("Road Trip")

        assertThat(repository.playlistByName("  road TRIP ")?.id).isEqualTo(id)
    }

    @Test
    fun `playlistByName returns null for a partial name or a name no playlist has`() = runBlocking {
        repository.createPlaylist("Road Trip")

        assertThat(repository.playlistByName("Road")).isNull()
        assertThat(repository.playlistByName("Beach")).isNull()
    }

    // ---- exportTracks

    @Test
    fun `exportTracks returns the playlist's tracks in order, keeps one hidden by the library filter, and drops one no longer on the phone`() =
        runBlocking {
            val t1 = m3uTrack(id = 1L, title = "t1", fileName = "t1.mp3")
            val t2 = m3uTrack(id = 2L, title = "t2", fileName = "t2.mp3")
            val t3 = m3uTrack(id = 3L, title = "t3", fileName = "t3.mp3") // hidden from tracks(), still in allTracks()
            every { mediaLibraryRepository.allTracks() } returns flowOf(listOf(t1, t2, t3))
            every { mediaLibraryRepository.tracks() } returns flowOf(listOf(t1, t2))
            // 99 is no longer on the phone.
            val id = repository.importPlaylist("Road Trip", listOf(3L, 99L, 1L, 2L))

            assertThat(repository.exportTracks(id)).containsExactly(t3, t1, t2).inOrder()
        }

    @Test
    fun `exportTracks of an empty playlist is empty`() = runBlocking {
        every { mediaLibraryRepository.allTracks() } returns flowOf(emptyList())
        every { mediaLibraryRepository.tracks() } returns flowOf(emptyList())
        val id = repository.createPlaylist("Empty")

        assertThat(repository.exportTracks(id)).isEmpty()
    }

    /** The row for [id], read through the DAO's Flow. */
    private suspend fun playlistRow(id: Long): PlaylistEntity {
        var row: PlaylistEntity? = null
        dao.playlists().test {
            row = awaitItem().single { it.id == id }
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(row)
    }
}
