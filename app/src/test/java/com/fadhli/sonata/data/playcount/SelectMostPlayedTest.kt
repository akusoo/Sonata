package com.fadhli.sonata.data.playcount

import android.net.Uri
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * [selectMostPlayed] is the real logic in the most-played row, and it's pure,
 * so these run on plain fixtures. Pinned rules:
 * - ordered by play count, descending
 * - ties on count: the most recent tap (`lastTappedAt`, descending) comes first
 * - the order of the input list is irrelevant
 * - a counted track missing from the library is skipped, and skipping it does
 *   not use up a slot toward the limit
 * - at most [MOST_PLAYED_LIMIT] (10) tracks by default
 * - empty input gives an empty list
 */
class SelectMostPlayedTest {

    // --- ordering ---

    @Test
    fun `orders tracks by play count descending`() {
        val counts = listOf(
            playCount(1L, count = 2, lastTappedAt = 100L),
            playCount(2L, count = 9, lastTappedAt = 100L),
            playCount(3L, count = 5, lastTappedAt = 100L),
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L, 2L, 3L)))

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `ties on count put the most recently tapped track first`() {
        val counts = listOf(
            playCount(1L, count = 5, lastTappedAt = 100L),
            playCount(2L, count = 5, lastTappedAt = 300L),
            playCount(3L, count = 5, lastTappedAt = 200L),
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L, 2L, 3L)))

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `a higher count beats a more recent tap`() {
        val counts = listOf(
            playCount(1L, count = 10, lastTappedAt = 100L),
            playCount(2L, count = 3, lastTappedAt = 999L),
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L, 2L)))

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `result does not depend on the order of the input counts`() {
        val counts = listOf(
            playCount(1L, count = 5, lastTappedAt = 100L),
            playCount(2L, count = 5, lastTappedAt = 300L),
            playCount(3L, count = 9, lastTappedAt = 50L),
        )
        val tracks = tracksFor(listOf(1L, 2L, 3L))

        val forward = selectMostPlayed(counts, tracks)
        val reversed = selectMostPlayed(counts.reversed(), tracks)

        assertThat(reversed.map { it.id }).isEqualTo(forward.map { it.id })
    }

    // --- missing tracks ---

    @Test
    fun `skips a counted track that is no longer in the library`() {
        val counts = listOf(
            playCount(1L, count = 5, lastTappedAt = 100L),
            playCount(2L, count = 9, lastTappedAt = 100L), // deleted from disk
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L)))

        assertThat(result.map { it.id }).containsExactly(1L)
    }

    @Test
    fun `a missing track does not use up a slot under the limit`() {
        // 99 is the most-played count but its file is gone. With limit = 2 the
        // result must still be the two highest tracks that exist, not one.
        val counts = listOf(
            playCount(99L, count = 100, lastTappedAt = 1L),
            playCount(1L, count = 5, lastTappedAt = 1L),
            playCount(2L, count = 4, lastTappedAt = 1L),
            playCount(3L, count = 3, lastTappedAt = 1L),
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L, 2L, 3L)), limit = 2)

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `returns empty when every counted track is missing`() {
        val counts = listOf(playCount(7L, count = 4, lastTappedAt = 1L))

        val result = selectMostPlayed(counts, emptyMap())

        assertThat(result).isEmpty()
    }

    // --- empty and limit ---

    @Test
    fun `empty counts give an empty list`() {
        val result = selectMostPlayed(emptyList(), tracksFor(listOf(1L, 2L)))

        assertThat(result).isEmpty()
    }

    @Test
    fun `MOST_PLAYED_LIMIT is 10`() {
        assertThat(MOST_PLAYED_LIMIT).isEqualTo(10)
    }

    @Test
    fun `returns at most MOST_PLAYED_LIMIT tracks by default`() {
        // Twelve tracks, play count equal to the id, so the top ten are 12 down to 3.
        val counts = (1L..12L).map { id -> playCount(id, count = id.toInt(), lastTappedAt = 0L) }
        val tracks = tracksFor((1L..12L).toList())

        val result = selectMostPlayed(counts, tracks)

        assertThat(result).hasSize(MOST_PLAYED_LIMIT)
        assertThat(result.map { it.id }).isEqualTo((12L downTo 3L).toList())
    }

    @Test
    fun `an explicit limit caps the result`() {
        val counts = (1L..5L).map { id -> playCount(id, count = id.toInt(), lastTappedAt = 0L) }

        val result = selectMostPlayed(counts, tracksFor((1L..5L).toList()), limit = 3)

        assertThat(result.map { it.id }).containsExactly(5L, 4L, 3L).inOrder()
    }

    @Test
    fun `returns every tracked track when fewer than the limit have plays`() {
        val counts = listOf(
            playCount(1L, count = 1, lastTappedAt = 1L),
            playCount(2L, count = 2, lastTappedAt = 1L),
        )

        val result = selectMostPlayed(counts, tracksFor(listOf(1L, 2L)))

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    // --- fixtures ---

    private fun playCount(trackId: Long, count: Int, lastTappedAt: Long) =
        PlayCountEntity(trackId = trackId, count = count, lastTappedAt = lastTappedAt)

    private fun tracksFor(ids: List<Long>): Map<Long, Track> =
        ids.associateWith { fakeTrack(it) }

    private fun fakeTrack(id: Long): Track = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
