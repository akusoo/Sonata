package com.fadhli.sonata.data.remote

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The remote catalog's id rules and missing rule (i135-a, decision 7), on an in-memory [FakeRemoteTrackDao]. Ids are
 * the id every existing feature stores (favorites, playlists, ratings, listens), so they must be stable: negative,
 * assigned once per `remoteId`, never reused, never changed by a later sync or URL change.
 *
 * Rows are never deleted: a song the complete sync did not see is marked `missing`, and comes back with its old id.
 */
class RemoteTrackRepositoryTest {

    private val dao = FakeRemoteTrackDao()
    private val repository = RemoteTrackRepository(dao)

    // --- id assignment ---

    @Test
    fun `new songs get negative ids counting down from minus one in page order`() = runTest {
        repository.upsertPage(listOf(song("a"), song("b"), song("c")), seenAt = 1_000L)

        assertThat(idsByRemoteId()).isEqualTo(mapOf("a" to -1L, "b" to -2L, "c" to -3L))
    }

    @Test
    fun `a later page continues below the lowest id already in the table`() = runTest {
        repository.upsertPage(listOf(song("a"), song("b")), seenAt = 1_000L)
        repository.upsertPage(listOf(song("c")), seenAt = 1_000L)

        assertThat(idsByRemoteId()).isEqualTo(mapOf("a" to -1L, "b" to -2L, "c" to -3L))
    }

    @Test
    fun `a song that comes back keeps its id and its row is updated, not duplicated`() = runTest {
        repository.upsertPage(listOf(song("a", title = "Old title")), seenAt = 1_000L)
        repository.upsertPage(listOf(song("a", title = "New title")), seenAt = 2_000L)
        repository.upsertPage(listOf(song("b")), seenAt = 2_000L)

        val rows = repository.allOnce()
        assertThat(rows.map { it.remoteId }).containsExactly("a", "b")
        assertThat(rows.first { it.remoteId == "a" }.id).isEqualTo(-1L)
        assertThat(rows.first { it.remoteId == "a" }.title).isEqualTo("New title")
        assertThat(rows.first { it.remoteId == "b" }.id).isEqualTo(-2L)
    }

    @Test
    fun `an id is never reused after its song goes missing, so a new song gets a fresh id`() = runTest {
        repository.upsertPage(listOf(song("a"), song("b")), seenAt = 1_000L)
        repository.markMissingNotSeenSince(syncStartedAt = 2_000L)
        repository.upsertPage(listOf(song("c")), seenAt = 3_000L)

        assertThat(idsByRemoteId()).isEqualTo(mapOf("a" to -1L, "b" to -2L, "c" to -3L))
    }

    @Test
    fun `a missing song that returns comes back with the same id and is not missing any more`() = runTest {
        repository.upsertPage(listOf(song("a")), seenAt = 1_000L)
        repository.markMissingNotSeenSince(syncStartedAt = 2_000L)
        assertThat(repository.allOnce().single().missing).isTrue()

        repository.upsertPage(listOf(song("a")), seenAt = 4_000L)

        val row = repository.allOnce().single()
        assertThat(row.id).isEqualTo(-1L)
        assertThat(row.missing).isFalse()
        assertThat(row.lastSeenAt).isEqualTo(4_000L)
    }

    // --- the missing rule ---

    @Test
    fun `a complete sync marks the song it did not see as missing and deletes nothing`() = runTest {
        repository.upsertPage(listOf(song("a"), song("b")), seenAt = 1_000L)

        // The next complete sync starts at 2_000 and only sees "a".
        repository.upsertPage(listOf(song("a")), seenAt = 2_000L)
        repository.markMissingNotSeenSince(syncStartedAt = 2_000L)

        val rows = repository.allOnce()
        assertThat(rows.map { it.remoteId }).containsExactly("a", "b")
        assertThat(rows.first { it.remoteId == "a" }.missing).isFalse()
        assertThat(rows.first { it.remoteId == "b" }.missing).isTrue()
    }

    @Test
    fun `marking missing on a table that is empty changes nothing`() = runTest {
        repository.markMissingNotSeenSince(syncStartedAt = 2_000L)

        assertThat(repository.allOnce()).isEmpty()
    }

    // --- empty and single pages ---

    @Test
    fun `an empty page changes no rows`() = runTest {
        repository.upsertPage(listOf(song("a")), seenAt = 1_000L)
        val before = repository.allOnce()

        repository.upsertPage(emptyList(), seenAt = 5_000L)

        assertThat(repository.allOnce()).isEqualTo(before)
    }

    @Test
    fun `a single new song is written with the seen time and not missing`() = runTest {
        repository.upsertPage(listOf(song("only")), seenAt = 7_000L)

        val row = repository.allOnce().single()
        assertThat(row.id).isEqualTo(-1L)
        assertThat(row.lastSeenAt).isEqualTo(7_000L)
        assertThat(row.missing).isFalse()
    }

    // --- mapping ---

    @Test
    fun `every song field is written to the row, with the artists list and the replay gain values`() = runTest {
        val full = RemoteSong(
            id = "s-101",
            title = "Paranoid Android",
            artist = "Radiohead",
            album = "OK Computer",
            albumId = "al-1",
            coverArt = "al-1",
            durationMs = 387_000L,
            track = 2,
            discNumber = 1,
            year = 1997,
            genre = "Alternative Rock",
            suffix = "flac",
            bitRate = 896,
            size = 45_678_901L,
            createdAtEpochSeconds = 1_686_853_800L,
            artists = listOf("Radiohead"),
            replayGain = RemoteReplayGain(trackGain = -6.84, albumGain = -7.12, trackPeak = 0.9998, albumPeak = 1.0),
        )

        repository.upsertPage(listOf(full), seenAt = 1_000L)

        val row = repository.allOnce().single()
        assertThat(row.remoteId).isEqualTo("s-101")
        assertThat(row.title).isEqualTo("Paranoid Android")
        assertThat(row.albumId).isEqualTo("al-1")
        assertThat(row.durationMs).isEqualTo(387_000L)
        assertThat(row.createdAtEpochSeconds).isEqualTo(1_686_853_800L)
        assertThat(row.artists).containsExactly("Radiohead")
        assertThat(row.trackGain).isEqualTo(-6.84)
        assertThat(row.albumGain).isEqualTo(-7.12)
        assertThat(row.trackPeak).isEqualTo(0.9998)
        assertThat(row.albumPeak).isEqualTo(1.0)
    }

    private suspend fun idsByRemoteId(): Map<String, Long> =
        repository.allOnce().associate { it.remoteId to it.id }

    private fun song(remoteId: String, title: String = "Song $remoteId") = RemoteSong(id = remoteId, title = title)
}
