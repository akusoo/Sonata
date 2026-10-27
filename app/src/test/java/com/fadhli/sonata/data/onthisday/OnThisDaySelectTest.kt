package com.fadhli.sonata.data.onthisday

import android.net.Uri
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * [selectOnThisDay] is the real logic of the "on this day" strip, and it is pure, so these run on plain fixtures.
 * The input is listened plays already inside the windows. Pinned rules:
 * - distinct tracks, ordered by number of listens, most first
 * - ties on count: the track whose most recent listen is latest comes first (its own latest listen, not its first)
 * - a listen whose track is missing from the library is skipped, and skipping it does not use up a slot
 * - at most [ON_THIS_DAY_LIMIT] (10) tracks, applied after skipping
 * - the order of the input does not matter; empty input gives an empty list
 */
class OnThisDaySelectTest {

    // --- ordering ---

    @Test
    fun `orders tracks by number of listens, most listened first`() {
        val listens = listensOf(1L to 100L) + listensOf(2L to 110L, 2L to 120L, 2L to 130L, 2L to 140L, 2L to 150L) +
            listensOf(3L to 160L, 3L to 170L, 3L to 180L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L, 3L)))

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `ties on listen count put the track with the most recent listen first`() {
        val listens = listensOf(1L to 100L, 1L to 200L) + listensOf(2L to 150L, 2L to 300L) + listensOf(3L to 999L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L, 3L)))

        assertThat(result.map { it.id }).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test
    fun `a tied track is ranked by its most recent listen, not by its first one`() {
        // Track 1: 100 and 900, so its latest is 900. Track 2: 500 and 500, so its latest is 500.
        val listens = listensOf(1L to 100L, 1L to 900L) + listensOf(2L to 500L, 2L to 500L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L)))

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `a higher listen count beats a more recent single listen`() {
        val listens = listensOf(1L to 100L, 1L to 110L) + listensOf(2L to 999L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L)))

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `the order of the input listens does not change the result`() {
        val listens = listensOf(1L to 100L, 1L to 200L) + listensOf(2L to 150L, 2L to 300L) +
            listensOf(3L to 400L, 3L to 410L, 3L to 420L)
        val tracks = tracksFor(listOf(1L, 2L, 3L))

        val forward = selectOnThisDay(listens, tracks)
        val reversed = selectOnThisDay(listens.reversed(), tracks)

        assertThat(reversed.map { it.id }).isEqualTo(forward.map { it.id })
    }

    // --- distinct ---

    @Test
    fun `a track with many listens appears once`() {
        val listens = listensOf(1L to 100L, 1L to 200L, 1L to 300L, 1L to 400L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L)))

        assertThat(result.map { it.id }).containsExactly(1L)
    }

    // --- tracks missing from the library ---

    @Test
    fun `a listened track missing from the library is left out`() {
        val listens = listensOf(99L to 100L, 99L to 200L) + listensOf(1L to 150L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L)))

        assertThat(result.map { it.id }).containsExactly(1L)
    }

    @Test
    fun `a missing track does not use up a slot under the limit`() {
        // Track 99 has the most listens but its file is gone. With limit 2 the result is still the two best tracks
        // that exist, not one.
        val listens = listensOf(99L to 1L, 99L to 2L, 99L to 3L, 99L to 4L, 99L to 5L, 99L to 6L, 99L to 7L) +
            listensOf(1L to 10L, 1L to 11L, 1L to 12L) + listensOf(2L to 20L, 2L to 21L) + listensOf(3L to 30L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L, 3L)), limit = 2)

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `returns empty when every listened track is missing`() {
        val listens = listensOf(7L to 100L)

        val result = selectOnThisDay(listens, emptyMap())

        assertThat(result).isEmpty()
    }

    // --- empty and limit ---

    @Test
    fun `empty listens give an empty list`() {
        val result = selectOnThisDay(emptyList(), tracksFor(listOf(1L, 2L)))

        assertThat(result).isEmpty()
    }

    @Test
    fun `ON_THIS_DAY_LIMIT is 10`() {
        assertThat(ON_THIS_DAY_LIMIT).isEqualTo(10)
    }

    @Test
    fun `returns at most ON_THIS_DAY_LIMIT tracks by default`() {
        // Twelve tracks, where track N has N listens: the top ten are 12 down to 3.
        val listens = (1L..12L).flatMap { id -> (1L..id).map { ListenBuilder.at(id, startedAt = id * 1_000L + it) } }

        val result = selectOnThisDay(listens, tracksFor((1L..12L).toList()))

        assertThat(result).hasSize(ON_THIS_DAY_LIMIT)
        assertThat(result.map { it.id }).isEqualTo((12L downTo 3L).toList())
    }

    @Test
    fun `an explicit limit caps the result`() {
        val listens = (1L..5L).flatMap { id -> (1L..id).map { ListenBuilder.at(id, startedAt = id * 1_000L + it) } }

        val result = selectOnThisDay(listens, tracksFor((1L..5L).toList()), limit = 3)

        assertThat(result.map { it.id }).containsExactly(5L, 4L, 3L).inOrder()
    }

    @Test
    fun `returns every listened track when fewer than the limit have listens`() {
        val listens = listensOf(1L to 100L) + listensOf(2L to 200L, 2L to 210L)

        val result = selectOnThisDay(listens, tracksFor(listOf(1L, 2L)))

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    // --- fixtures ---

    /** One listened play per (trackId to startedAt) pair. */
    private fun listensOf(vararg plays: Pair<Long, Long>): List<ListenEntity> =
        plays.map { (trackId, startedAt) -> ListenBuilder.at(trackId, startedAt) }

    private fun tracksFor(ids: List<Long>): Map<Long, Track> = ids.associateWith { fakeTrack(it) }

    private object ListenBuilder {
        fun at(trackId: Long, startedAt: Long): ListenEntity = ListenEntity(
            trackId = trackId,
            startedAt = startedAt,
            listenedMs = 30_000L,
            durationMs = 180_000L,
            source = "QUEUE",
        )
    }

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
