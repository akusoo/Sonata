package com.fadhli.sonata.data.collections

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * [selectNeverPlayed] is the whole "never played" collection (i53-b), and it is pure, so these run on plain fixtures.
 *
 * DECISION (i53-b, from the handoff's DONE MEANS "leaves the list after being listened to past #52's threshold"):
 * "never played" means no LISTENED play in #52's history. LISTENED is `listenedMs >= min(30 s, duration / 2)`
 * (`ListenRules`). So:
 * - a play skipped before the threshold does not count as listened, and the track stays in the list;
 * - tap counts (`play_counts`) are NOT used. A track tapped but never listened to stays in the list, and the function
 *   takes no tap counts at all;
 * - the caller passes LISTENED-only ids (`ListenRepository.listenedTrackIds`, pinned by `ListenDaoTest`), so skip rows
 *   never reach this function.
 *
 * Pinned rules, the same tie rule as `selectRecentlyAdded`:
 * - newest [Track.dateAddedSeconds] first, ties by title (case-insensitive), then by id
 * - no limit: every never-played track is returned, however many there are
 * - listened ids with no matching library track (a deleted file) are ignored
 * - empty library, or every track listened, gives an empty list
 */
class SelectNeverPlayedTest {

    // --- listened tracks are excluded ---

    @Test
    fun `a track with a listen is excluded`() {
        val tracks = listOf(track(1L, "Heard", 200L), track(2L, "Unheard", 100L))

        val result = selectNeverPlayed(tracks, listenedTrackIds = setOf(1L))

        assertThat(result.map { it.id }).containsExactly(2L)
    }

    @Test
    fun `a track whose only play was a skip is not in the listened ids, so it stays`() {
        // The caller passes listened-only ids. A track whose only play was skipped before the threshold has no id in
        // that set, so it is still returned here. ListenDaoTest pins that the set leaves out skip-only tracks.
        val skippedOnly = track(2L, "Skipped once", 200L)
        val heard = track(1L, "Heard", 100L)

        val result = selectNeverPlayed(listOf(heard, skippedOnly), listenedTrackIds = setOf(1L))

        assertThat(result).containsExactly(skippedOnly)
    }

    @Test
    fun `listened ids of tracks no longer in the library are ignored`() {
        val kept = track(1L, "Kept", 200L)
        val other = track(2L, "Other", 100L)

        val withDeletedHistory = selectNeverPlayed(listOf(kept, other), listenedTrackIds = setOf(1L, 42L, 99L))
        val withoutDeletedHistory = selectNeverPlayed(listOf(kept, other), listenedTrackIds = setOf(1L))

        assertThat(withDeletedHistory).containsExactly(other)
        assertThat(withDeletedHistory).isEqualTo(withoutDeletedHistory)
    }

    // --- order ---

    @Test
    fun `with no listens every track is returned, newest first`() {
        val tracks = listOf(track(1L, "A", 100L), track(2L, "B", 300L), track(3L, "C", 200L))

        val result = selectNeverPlayed(tracks, listenedTrackIds = emptySet())

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `date added beats title`() {
        // The newer track has the later title; it still comes first.
        val tracks = listOf(track(1L, "Aardvark", 100L), track(2L, "Zebra", 200L))

        val result = selectNeverPlayed(tracks, listenedTrackIds = emptySet())

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `ties on date added are ordered by title, ignoring case`() {
        // A plain String compare puts "Banana" ahead of "apple".
        val tracks = listOf(track(1L, "cherry", 500L), track(2L, "Banana", 500L), track(3L, "apple", 500L))

        val result = selectNeverPlayed(tracks, listenedTrackIds = emptySet())

        assertThat(result.map { it.id }).containsExactly(3L, 2L, 1L).inOrder()
    }

    @Test
    fun `ties on date added and title are ordered by id`() {
        // "Same" and "same" are equal once case is ignored, so the id decides.
        val tracks = listOf(track(9L, "Same", 500L), track(4L, "Same", 500L), track(7L, "same", 500L), track(3L, "apple", 500L))

        val result = selectNeverPlayed(tracks, listenedTrackIds = emptySet())

        assertThat(result.map { it.id }).containsExactly(3L, 4L, 7L, 9L).inOrder()
    }

    @Test
    fun `the input order does not change the result`() {
        val tracks = listOf(
            track(1L, "A", 100L),
            track(2L, "B", 300L),
            track(3L, "b", 300L),
            track(4L, "C", 200L),
        )

        val forward = selectNeverPlayed(tracks, listenedTrackIds = setOf(4L))
        val reversed = selectNeverPlayed(tracks.reversed(), listenedTrackIds = setOf(4L))

        assertThat(reversed.map { it.id }).isEqualTo(forward.map { it.id })
    }

    // --- no limit ---

    @Test
    fun `returns every never-played track with no limit, newest first`() {
        // 500 tracks, dateAddedSeconds = id. A cap (like the recently added page's 100) would drop the oldest 400.
        val tracks = (1L..500L).map { id -> track(id, "Track $id", id) }

        val result = selectNeverPlayed(tracks, listenedTrackIds = emptySet())

        assertThat(result).hasSize(500)
        assertThat(result.first().id).isEqualTo(500L)
        assertThat(result.last().id).isEqualTo(1L)
    }

    @Test
    fun `listened tracks are removed before the rest is returned in full`() {
        // Every odd id is listened to, so 250 of 500 remain, all of them even and still newest first.
        val tracks = (1L..500L).map { id -> track(id, "Track $id", id) }
        val listened = (1L..500L).filter { it % 2 == 1L }.toSet()

        val result = selectNeverPlayed(tracks, listenedTrackIds = listened)

        assertThat(result).hasSize(250)
        assertThat(result.map { it.id }).isEqualTo((500L downTo 2L step 2).toList())
    }

    // --- empty ---

    @Test
    fun `an empty library gives an empty list`() {
        assertThat(selectNeverPlayed(emptyList(), listenedTrackIds = setOf(1L))).isEmpty()
    }

    @Test
    fun `when every track has been listened to the result is empty`() {
        val tracks = listOf(track(1L, "A", 100L), track(2L, "B", 200L))

        assertThat(selectNeverPlayed(tracks, listenedTrackIds = setOf(1L, 2L))).isEmpty()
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
