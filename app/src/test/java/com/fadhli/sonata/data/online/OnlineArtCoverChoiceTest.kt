package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * "Change cover" and "remove online cover" (i116-c, decisions 2 and 3) on [OnlineArtRepository]: the state
 * transitions of `online_album_art` and the cached file. The sheet and the menu are the UI's job; this is what they
 * call.
 *
 * CONTRACT (stubs in data/online/OnlineArtRepository.kt): candidateIdsFor, chooseCover, removeCover. Existing
 * pieces used as they are: OnlineFetchOutcome, shouldQueryOnlineAlbum, OnlineArtTestFakes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineArtCoverChoiceTest {

    @get:Rule val temp = TemporaryFolder()

    private val key = onlineAlbumKey("Abbey Road", "The Beatles")!!
    private val dao = FakeOnlineAlbumArtDao()
    private lateinit var artDir: File
    private lateinit var api: FakeOnlineArtApi
    private lateinit var repository: OnlineArtRepository

    private fun setUp(download: Boolean = true) {
        artDir = File(temp.root, "online-art")
        api = FakeOnlineArtApi(download = download)
        repository = OnlineArtRepository(dao, api, artDir, now = { 5_000L }, genreDao = FakeOnlineGenreDao())
    }

    /** A cached file with bytes [9], so a replacement is visible by its content. */
    private fun writeStaleCover() {
        repository.imageFile(key).also { it.parentFile?.mkdirs() }.writeBytes(byteArrayOf(9))
    }

    private suspend fun seedFound(releaseId: String = "r1", candidates: String? = "r1,r2,r3") {
        dao.upsert(OnlineAlbumArtEntity(key, "FOUND", releaseId, "g1", candidates, 1L))
    }

    private suspend fun seedRemoved(candidates: String? = "r1,r2") {
        dao.upsert(OnlineAlbumArtEntity(key, "REMOVED", null, null, candidates, 1L))
    }

    // --- candidates ---------------------------------------------------------------------------------

    @Test
    fun `there are no candidates without a row`() = runTest {
        setUp()

        assertThat(repository.candidateIdsFor(key)).isEmpty()
    }

    @Test
    fun `the candidates of a FOUND album are the release ids its row remembers, best first`() = runTest {
        setUp()
        seedFound(candidates = "r1,r2,r3")

        assertThat(repository.candidateIdsFor(key)).containsExactly("r1", "r2", "r3").inOrder()
    }

    // --- change cover -------------------------------------------------------------------------------

    @Test
    fun `change cover stores FOUND with the chosen release and replaces the cached file`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2,r3")
        writeStaleCover()

        val outcome = repository.chooseCover(key, "r2") { true }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Done)
        val row = dao.get(key)!!
        assertThat(row.status).isEqualTo("FOUND")
        assertThat(row.releaseId).isEqualTo("r2")
        assertThat(row.candidateIds).isEqualTo("r1,r2,r3")
        assertThat(api.downloads).containsExactly("r2")
        assertThat(api.searches).isEmpty()
        assertThat(repository.imageFile(key).readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
    }

    @Test
    fun `change cover whose download fails keeps the old cover and the old row`() = runTest {
        setUp(download = false)
        seedFound(releaseId = "r1", candidates = "r1,r2,r3")
        writeStaleCover()

        val outcome = repository.chooseCover(key, "r2") { true }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Failed)
        assertThat(dao.get(key)!!.releaseId).isEqualTo("r1")
        assertThat(repository.imageFile(key).readBytes()).isEqualTo(byteArrayOf(9))
    }

    @Test
    fun `change cover with the gate closed makes no request and changes nothing`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2,r3")
        writeStaleCover()

        val outcome = repository.chooseCover(key, "r2") { false }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Blocked)
        assertThat(api.requestCount).isEqualTo(0)
        assertThat(dao.get(key)!!.releaseId).isEqualTo("r1")
        assertThat(repository.imageFile(key).readBytes()).isEqualTo(byteArrayOf(9))
    }

    @Test
    fun `change cover on a REMOVED album brings it back as FOUND with the chosen release`() = runTest {
        setUp()
        seedRemoved(candidates = "r1,r2")

        val outcome = repository.chooseCover(key, "r2") { true }

        assertThat(outcome).isEqualTo(OnlineFetchOutcome.Done)
        val row = dao.get(key)!!
        assertThat(row.status).isEqualTo("FOUND")
        assertThat(row.releaseId).isEqualTo("r2")
        assertThat(row.candidateIds).isEqualTo("r1,r2")
        assertThat(repository.imageFile(key).exists()).isTrue()
    }

    // --- remove cover -------------------------------------------------------------------------------

    @Test
    fun `remove cover deletes the cached file and stores REMOVED`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2,r3")
        writeStaleCover()

        repository.removeCover(key)

        assertThat(repository.imageFile(key).exists()).isFalse()
        assertThat(repository.rowFor(key)).isEqualTo(OnlineArtRow(OnlineArtStatus.REMOVED, 5_000L))
        assertThat(dao.get(key)!!.releaseId).isNull()
    }

    @Test
    fun `remove cover keeps the candidate ids, so a removed album can still be given a cover`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2,r3")
        writeStaleCover()

        repository.removeCover(key)

        assertThat(repository.candidateIdsFor(key)).containsExactly("r1", "r2", "r3").inOrder()
    }

    @Test
    fun `remove cover on an album with no cached file still stores REMOVED`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1")

        repository.removeCover(key)

        assertThat(repository.rowFor(key)?.status).isEqualTo(OnlineArtStatus.REMOVED)
    }

    @Test
    fun `a removed album is never queried again automatically, however long after`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1")
        repository.removeCover(key)

        val row = repository.rowFor(key)!!

        assertThat(shouldQueryOnlineAlbum(row.status, row.fetchedAt, now = row.fetchedAt + 400L * 24 * 60 * 60 * 1000))
            .isFalse()
    }

    // --- candidate thumbnail (on demand, never stored) ----------------------------------------------

    @Test
    fun `a candidate thumbnail is the downloaded bytes and writes no row and no file`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2")
        writeStaleCover()

        val bytes = repository.candidateThumbnail("r2") { true }

        assertThat(bytes).isEqualTo(byteArrayOf(1, 2, 3))
        assertThat(api.downloads).containsExactly("r2")
        assertThat(dao.get(key)!!.releaseId).isEqualTo("r1")
        assertThat(repository.imageFile(key).readBytes()).isEqualTo(byteArrayOf(9))
        assertThat(artDir.listFiles()!!.map { it.name }).containsExactly(repository.imageFile(key).name)
    }

    @Test
    fun `a candidate thumbnail with the gate closed makes no request`() = runTest {
        setUp()

        assertThat(repository.candidateThumbnail("r2") { false }).isNull()
        assertThat(api.requestCount).isEqualTo(0)
    }

    @Test
    fun `a candidate thumbnail whose download fails is null`() = runTest {
        setUp(download = false)

        assertThat(repository.candidateThumbnail("r2") { true }).isNull()
    }

    @Test
    fun `a candidate list from a search holds up to eight ranked ids, not only the verified ones`() = runTest {
        setUp()
        api.search = OnlineFixtures.abbeyRoadSearch()
        val album = LocalAlbumForMatch("Abbey Road", "The Beatles", 17)

        repository.fetch(key, album) { true }

        val ids = repository.candidateIdsFor(key)
        assertThat(ids.first()).isEqualTo(dao.get(key)!!.releaseId)
        assertThat(ids.size).isAtMost(8)
        assertThat(ids).containsNoDuplicates()
    }

    // --- the memory-cache epoch and the current release (i116-c) -------------------------------------

    @Test
    fun `change cover bumps the cache epoch, so the album's new image is not served from the old bitmap`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1,r2")
        val before = repository.cacheEpoch.value

        repository.chooseCover(key, "r2") { true }

        assertThat(repository.cacheEpoch.value).isGreaterThan(before)
    }

    @Test
    fun `a change cover that fails does not bump the cache epoch`() = runTest {
        setUp(download = false)
        seedFound(releaseId = "r1", candidates = "r1,r2")
        val before = repository.cacheEpoch.value

        repository.chooseCover(key, "r2") { true }

        assertThat(repository.cacheEpoch.value).isEqualTo(before)
    }

    @Test
    fun `remove cover bumps the cache epoch, so a later choice cannot show the removed image`() = runTest {
        setUp()
        seedFound(releaseId = "r1", candidates = "r1")
        val before = repository.cacheEpoch.value

        repository.removeCover(key)

        assertThat(repository.cacheEpoch.value).isGreaterThan(before)
    }

    @Test
    fun `the current release is the row's release id, and null without a row or once removed`() = runTest {
        setUp()
        assertThat(repository.currentReleaseIdFor(key)).isNull()

        seedFound(releaseId = "r2", candidates = "r1,r2")
        assertThat(repository.currentReleaseIdFor(key)).isEqualTo("r2")

        repository.removeCover(key)
        assertThat(repository.currentReleaseIdFor(key)).isNull()
    }
}
