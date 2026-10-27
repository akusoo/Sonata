package com.fadhli.sonata.data.collections

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * [selectRecentlyAdded] is the whole "recently added" collection, and it is pure, so these run on plain fixtures.
 * Pinned rules:
 * - newest [Track.dateAddedSeconds] first
 * - ties on date: title ascending, case-insensitive (so "apple" sorts before "Banana")
 * - ties on date and title (ignoring case): id ascending
 * - the input order does not matter
 * - at most [RECENTLY_ADDED_LIMIT] (100) tracks by default, and the limit is applied after sorting
 * - empty input gives an empty list
 */
class AutoCollectionsTest {

    // --- ordering ---

    @Test
    fun `orders tracks by date added, newest first`() {
        val tracks = listOf(track(1L, "A", 100L), track(2L, "B", 300L), track(3L, "C", 200L))

        val result = selectRecentlyAdded(tracks)

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `date added beats title`() {
        // The newer track has the later title; it still comes first.
        val tracks = listOf(track(1L, "Aardvark", 100L), track(2L, "Zebra", 200L))

        val result = selectRecentlyAdded(tracks)

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `ties on date added are ordered by title, ignoring case`() {
        // A plain String compare puts "Banana" (uppercase B sorts before lowercase) ahead of "apple".
        val tracks = listOf(track(1L, "cherry", 500L), track(2L, "Banana", 500L), track(3L, "apple", 500L))

        val result = selectRecentlyAdded(tracks)

        assertThat(result.map { it.id }).containsExactly(3L, 2L, 1L).inOrder()
    }

    @Test
    fun `ties on date added and title are ordered by id`() {
        // "Same" and "same" are equal once case is ignored, so the id decides.
        val tracks = listOf(track(9L, "Same", 500L), track(4L, "Same", 500L), track(7L, "same", 500L))

        val result = selectRecentlyAdded(tracks)

        assertThat(result.map { it.id }).containsExactly(4L, 7L, 9L).inOrder()
    }

    @Test
    fun `the input order does not change the result`() {
        val tracks = listOf(
            track(1L, "A", 100L),
            track(2L, "B", 300L),
            track(3L, "b", 300L),
            track(4L, "C", 200L),
        )

        val forward = selectRecentlyAdded(tracks)
        val reversed = selectRecentlyAdded(tracks.reversed())

        assertThat(reversed.map { it.id }).isEqualTo(forward.map { it.id })
    }

    // --- limit ---

    @Test
    fun `RECENTLY_ADDED_LIMIT is 100`() {
        assertThat(RECENTLY_ADDED_LIMIT).isEqualTo(100)
    }

    @Test
    fun `keeps only the 100 newest tracks by default`() {
        // 150 tracks in ascending id order with dateAddedSeconds = id, so the newest 100 are ids 150 down to 51.
        // Applying the limit before sorting would keep ids 1 to 100 instead.
        val tracks = (1L..150L).map { id -> track(id, "Track $id", id) }

        val result = selectRecentlyAdded(tracks)

        assertThat(result).hasSize(RECENTLY_ADDED_LIMIT)
        assertThat(result.map { it.id }).isEqualTo((150L downTo 51L).toList())
    }

    @Test
    fun `an explicit limit caps the result after sorting`() {
        val tracks = (1L..5L).map { id -> track(id, "Track $id", id) }

        val result = selectRecentlyAdded(tracks, limit = 2)

        assertThat(result.map { it.id }).containsExactly(5L, 4L).inOrder()
    }

    @Test
    fun `fewer tracks than the limit are all returned`() {
        val tracks = listOf(track(1L, "A", 100L), track(2L, "B", 200L))

        val result = selectRecentlyAdded(tracks)

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    // --- empty ---

    @Test
    fun `empty input gives an empty list`() {
        assertThat(selectRecentlyAdded(emptyList())).isEmpty()
    }

    // --- fixtures ---

    private fun track(id: Long, title: String, dateAddedSeconds: Long): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = dateAddedSeconds,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
