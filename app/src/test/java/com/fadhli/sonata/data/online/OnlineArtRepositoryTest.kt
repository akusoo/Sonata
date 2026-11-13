package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.db.OnlineGenreEntity
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineArtRepositoryTest {

    @get:Rule val temp = TemporaryFolder()

    private val album = LocalAlbumForMatch("Abbey Road", "The Beatles", 17)
    private val key = onlineAlbumKey("Abbey Road", "The Beatles")!!
    private val dao = FakeOnlineAlbumArtDao()
    private val genres = FakeOnlineGenreDao()
    private lateinit var artDir: File

    private var clears = 0

    private fun repository(api: FakeOnlineArtApi): OnlineArtRepository {
        artDir = File(temp.root, "online-art")
        return OnlineArtRepository(dao, api, artDir, now = { 1234L }, onCleared = { clears++ }, genreDao = genres)
    }

    @Test
    fun `the image file name is the sha1 of the key plus jpg`() {
        // sha1("abc") = a9993e364706816aba3e25717850c26c9cd0d89d
        assertThat(onlineArtFileName("abc")).isEqualTo("a9993e364706816aba3e25717850c26c9cd0d89d.jpg")
    }

    @Test
    fun `a match downloads the image into the art folder and caches a FOUND row`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)

        val outcome = repository.fetch(key, album) { true }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Done)
        assertThat(repository.imageFile(key).exists()).isTrue()
        assertThat(repository.imageFile(key).parentFile).isEqualTo(artDir)
        val row = dao.get(key)!!
        assertThat(row.status).isEqualTo("FOUND")
        assertThat(row.releaseId).isEqualTo("d6010be3-98f8-422c-a6c9-787e2e491e58")
        assertThat(row.releaseGroupId).isEqualTo("9162580e-5df4-32de-80cc-f45a8d8a9b1d")
        assertThat(row.candidateIds!!.split(",").first()).isEqualTo(row.releaseId)
        assertThat(row.fetchedAt).isEqualTo(1234L)
    }

    @Test
    fun `no acceptable release caches NOT_FOUND and downloads nothing`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.emptySearch())
        val repository = repository(api)

        assertThat(repository.fetch(key, album) { true }).isEqualTo(OnlineFetchOutcome.Done)

        assertThat(dao.get(key)!!.status).isEqualTo("NOT_FOUND")
        assertThat(api.downloads).isEmpty()
        assertThat(repository.rowFor(key)).isEqualTo(OnlineArtRow(OnlineArtStatus.NOT_FOUND, 1234L))
    }

    @Test
    fun `a failed search is a temporary failure and caches nothing`() = runTest {
        val api = FakeOnlineArtApi(search = null)
        val repository = repository(api)

        assertThat(repository.fetch(key, album) { true }).isEqualTo(OnlineFetchOutcome.Failed)
        assertThat(dao.get(key)).isNull()
    }

    @Test
    fun `a failed download is temporary, not NOT_FOUND`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch(), download = false)
        val repository = repository(api)

        assertThat(repository.fetch(key, album) { true }).isEqualTo(OnlineFetchOutcome.Failed)
        assertThat(dao.get(key)).isNull()
    }

    @Test
    fun `a closed gate makes no request at all`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)

        assertThat(repository.fetch(key, album) { false }).isEqualTo(OnlineFetchOutcome.Blocked)
        assertThat(api.requestCount).isEqualTo(0)
    }

    @Test
    fun `the gate is checked before every request, so closing it mid-fetch stops the rest`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)
        var open = true
        api.front = { open = false; true }

        val outcome = repository.fetch(key, album) { open }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Blocked)
        assertThat(api.downloads).isEmpty()
        assertThat(dao.get(key)).isNull()
    }

    /**
     * i116-c decision 4: "Clear online data" deletes FOUND and NOT_FOUND rows and every cached file, but KEEPS REMOVED
     * rows (the user's own "remove cover" decisions, not fetched data) together with their candidate ids.
     * This replaces the i116-a expectation that REMOVED rows were deleted too.
     */
    @Test
    fun `clearing deletes the FOUND and NOT_FOUND rows and every file, but keeps REMOVED rows`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)
        repository.fetch(key, album) { true }
        dao.upsert(OnlineAlbumArtEntity("notfound", "NOT_FOUND", null, null, null, 1L))
        dao.upsert(OnlineAlbumArtEntity("removed", "REMOVED", null, null, "r1,r2", 1L))
        File(artDir, "stray.jpg").writeBytes(byteArrayOf(9))

        repository.clearOnlineData()

        assertThat(dao.allOnce()).containsExactly(OnlineAlbumArtEntity("removed", "REMOVED", null, null, "r1,r2", 1L))
        assertThat(repository.imageFile(key).exists()).isFalse()
        assertThat(File(artDir, "stray.jpg").exists()).isFalse()
    }

    @Test
    fun `clear online data deletes every online_genre row, fetched genres and NOT_FOUND genre rows alike`() = runTest {
        val repository = repository(FakeOnlineArtApi())
        genres.upsert(OnlineGenreEntity("album-a", "indie rock", "RELEASE_GROUP", "rg-1", 1L))
        genres.upsert(OnlineGenreEntity("album-b", null, "ARTIST", null, 2L))

        repository.clearOnlineData()

        assertThat(genres.allOnce()).isEmpty()
    }

    @Test
    fun `clear online data leaves the art REMOVED decisions alone and still clears the genre rows`() = runTest {
        val repository = repository(FakeOnlineArtApi())
        dao.upsert(OnlineAlbumArtEntity("removed", "REMOVED", "r1", "rg-1", null, 1L))
        genres.upsert(OnlineGenreEntity("removed", "rock", "RELEASE_GROUP", "rg-1", 1L))

        repository.clearOnlineData()

        assertThat(dao.allOnce().map { it.albumKey }).containsExactly("removed")
        assertThat(genres.allOnce()).isEmpty()
    }

    @Test
    fun `clearing tells the queue so handled albums can be queried again`() = runTest {
        val repository = repository(FakeOnlineArtApi())

        repository.clearOnlineData()

        assertThat(clears).isEqualTo(1)
    }

    @Test
    fun `clearing on a fresh install is a no-op`() = runTest {
        val repository = repository(FakeOnlineArtApi())

        repository.clearOnlineData()

        assertThat(dao.allOnce()).isEmpty()
    }

    @Test
    fun `a clear while a download is in flight leaves no file and no row behind`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)
        api.onDownload = { kotlinx.coroutines.runBlocking { repository.clearOnlineData() } }

        repository.fetch(key, album) { true }

        assertThat(dao.allOnce()).isEmpty()
        assertThat(repository.imageFile(key).exists()).isFalse()
    }

    // --- an in-flight fetch must not overwrite the user's remove / change decisions ---

    @Test
    fun `a remove while a download is in flight keeps the row REMOVED and caches no file`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)
        api.onDownload = { api.onDownload = {}; kotlinx.coroutines.runBlocking { repository.removeCover(key) } }

        repository.fetch(key, album) { true }

        assertThat(dao.get(key)!!.status).isEqualTo("REMOVED")
        assertThat(dao.get(key)!!.releaseId).isNull()
        assertThat(repository.imageFile(key).exists()).isFalse()
        assertThat(artDir.listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun `a change cover while a download is in flight keeps the chosen release and its file`() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)
        api.onDownload = {
            // The user's choice downloads different bytes ([7]) than the fetch ([1, 2, 3]).
            api.onDownload = { file -> file.writeBytes(byteArrayOf(7)) }
            kotlinx.coroutines.runBlocking { repository.chooseCover(key, "chosen") { true } }
        }

        repository.fetch(key, album) { true }

        assertThat(dao.get(key)!!.status).isEqualTo("FOUND")
        assertThat(dao.get(key)!!.releaseId).isEqualTo("chosen")
        assertThat(repository.imageFile(key).readBytes()).isEqualTo(byteArrayOf(7))
        assertThat(artDir.listFiles().orEmpty().toList()).containsExactly(repository.imageFile(key))
    }

    @Test
    fun `change cover whose download is overtaken by a clear stores nothing and reports Failed`() = runTest {
        val api = FakeOnlineArtApi()
        val repository = repository(api)
        api.onDownload = { kotlinx.coroutines.runBlocking { repository.clearOnlineData() } }

        val outcome = repository.chooseCover(key, "r2") { true }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Failed)
        assertThat(dao.get(key)).isNull()
        assertThat(repository.imageFile(key).exists()).isFalse()
    }

    // --- foundArt(): the albums whose online image may be shown ---

    @Test
    fun foundArt_isEmptyOnAFreshInstall() = runTest {
        val repository = repository(FakeOnlineArtApi())

        repository.foundArt().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun foundArt_listsOnlyFoundRowsWhoseImageFileExists() = runTest {
        val repository = repository(FakeOnlineArtApi())
        val withFile = "blue train|john coltrane"
        val foundNoFile = "kind of blue|miles davis"
        val notFoundWithFile = "thriller|michael jackson"
        val removedWithFile = "abbey road|the beatles"
        dao.upsert(OnlineAlbumArtEntity(withFile, "FOUND", "r1", null, null, 1L))
        dao.upsert(OnlineAlbumArtEntity(foundNoFile, "FOUND", "r2", null, null, 1L))
        dao.upsert(OnlineAlbumArtEntity(notFoundWithFile, "NOT_FOUND", null, null, null, 1L))
        dao.upsert(OnlineAlbumArtEntity(removedWithFile, "REMOVED", "r3", null, null, 1L))
        writeImage(repository, withFile)
        writeImage(repository, notFoundWithFile)
        writeImage(repository, removedWithFile)

        repository.foundArt().test {
            assertThat(awaitItem()).isEqualTo(mapOf(withFile to repository.imageFile(withFile)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun foundArt_reEmitsWhenAFoundRowIsWrittenAndWhenTheDataIsCleared() = runTest {
        val repository = repository(FakeOnlineArtApi())

        repository.foundArt().test {
            assertThat(awaitItem()).isEmpty()

            writeImage(repository, key)
            dao.upsert(OnlineAlbumArtEntity(key, "FOUND", "r1", null, null, 1L))
            assertThat(awaitItem()).isEqualTo(mapOf(key to repository.imageFile(key)))

            repository.clearOnlineData()
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun foundArt_reEmitsWhenAFetchCachesAFoundAlbum() = runTest {
        val api = FakeOnlineArtApi(search = OnlineFixtures.abbeyRoadSearch())
        val repository = repository(api)

        repository.foundArt().test {
            assertThat(awaitItem()).isEmpty()

            repository.fetch(key, album) { true }
            assertThat(awaitItem()).isEqualTo(mapOf(key to repository.imageFile(key)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- cacheEpoch: bumped by every clear, part of the online memory-cache key ---

    @Test
    fun cacheEpochStartsAtZeroAndIsBumpedByEveryClear() = runTest {
        val repository = repository(FakeOnlineArtApi())

        repository.cacheEpoch.test {
            assertThat(awaitItem()).isEqualTo(0)

            repository.clearOnlineData()
            assertThat(awaitItem()).isEqualTo(1)

            repository.clearOnlineData()
            assertThat(awaitItem()).isEqualTo(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun writeImage(repository: OnlineArtRepository, albumKey: String) {
        repository.imageFile(albumKey).also { it.parentFile?.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
    }
}
