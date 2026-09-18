package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * Covers [reconcileRestoredQueue]'s queue restoration logic: filtering saved
 * track IDs down to only those in the device's current library, remapping the
 * current-play index, and handling edge cases (empty queue, out-of-bounds
 * index, tracks deleted since last session).
 */
class ReconcileRestoredQueueTest {

    /**
     * Creates a fake [Track] with sensible defaults for testing. All fields
     * are deterministic based on [id] to avoid repetitive fixture construction.
     */
    private fun createFakeTrack(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist $id",
    ): Track {
        return Track(
            id = id,
            title = title,
            artist = artist,
            artistId = 10 + id,
            album = "Album $id",
            albumId = 100 + id,
            durationMs = 180_000L,
            trackNumber = id.toInt(),
            dateAddedSeconds = 1_000_000L + id * 100,
            contentUri = mockk<Uri>(relaxed = true),
            albumArtUri = mockk<Uri>(relaxed = true),
        )
    }

    // ============ HAPPY PATH ============

    @Test
    fun `all saved tracks still available in order, currentIndex unchanged`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 1, available)

        assertThat(result).isNotNull()
        assertThat(result!!.tracks).hasSize(3)
        assertThat(result.tracks.map { it.id }).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(result.currentIndex).isEqualTo(1)
    }

    // ============ SAVED ORDER PRESERVATION ============

    @Test
    fun `restores in saved order, not availableTracks order, when they differ`() {
        // Saved in order 3, 1, 2 (will cause tracks to be reordered from availableTracks)
        val saved = listOf(3L, 1L, 2L)
        // availableTracks is in order 1, 2, 3 (different order)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNotNull()
        // Must preserve saved order (3, 1, 2), not availableTracks order
        assertThat(result!!.tracks.map { it.id })
            .containsExactly(3L, 1L, 2L)
            .inOrder()
        assertThat(result.currentIndex).isEqualTo(0)
    }

    // ============ TRACK DELETION / FILTERING ============

    @Test
    fun `filters out deleted tracks, preserving saved order of survivors`() {
        // Saved: 1, 2, 3, 4, 5; available: only 1, 3, 5 (2 and 4 deleted)
        val saved = listOf(1L, 2L, 3L, 4L, 5L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(3),
            createFakeTrack(5),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 2, available)

        assertThat(result).isNotNull()
        assertThat(result!!.tracks.map { it.id }).containsExactly(1L, 3L, 5L).inOrder()
    }

    @Test
    fun `remaps currentIndex to new position of same track when some tracks deleted before it`() {
        // Saved: [1, 2, 3, 4, 5], currentIndex = 3 (track 4 was playing)
        // Available: [1, 3, 5] (only, 2 and 4 deleted)
        // In filtered list [1, 3, 5], track 4 is gone, so fall back to index 0
        // (But if we test with track 5 being current, which survives, it maps to index 2)
        val saved = listOf(1L, 2L, 3L, 4L, 5L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(3),
            createFakeTrack(5),
        )

        // Current was track 5 (index 4 in saved list)
        val result = reconcileRestoredQueue(saved, savedIndex = 4, available)

        assertThat(result).isNotNull()
        // Track 5 is now at index 2 in the filtered list
        assertThat(result!!.currentIndex).isEqualTo(2)
        assertThat(result.tracks[2].id).isEqualTo(5L)
    }

    // ============ CURRENT TRACK DELETED ============

    @Test
    fun `falls back to index 0 when the originally-current track was itself deleted`() {
        val saved = listOf(1L, 2L, 3L, 4L, 5L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(3),
            createFakeTrack(5),
        )

        // Current was track 4 (index 3), which is deleted
        val result = reconcileRestoredQueue(saved, savedIndex = 3, available)

        assertThat(result).isNotNull()
        // Falls back to index 0
        assertThat(result!!.currentIndex).isEqualTo(0)
        assertThat(result.tracks[0].id).isEqualTo(1L)
    }

    // ============ OUT OF BOUNDS INDEX ============

    @Test
    fun `falls back to index 0 when savedIndex is negative`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = -1, available)

        assertThat(result).isNotNull()
        assertThat(result!!.currentIndex).isEqualTo(0)
    }

    @Test
    fun `falls back to index 0 when savedIndex is greater than or equal to savedTrackIds size`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
        )

        // Index 5 is out of bounds for a list of size 3
        val result = reconcileRestoredQueue(saved, savedIndex = 5, available)

        assertThat(result).isNotNull()
        assertThat(result!!.currentIndex).isEqualTo(0)
    }

    @Test
    fun `falls back to index 0 when savedIndex equals savedTrackIds size`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
        )

        // Index 3 is just past the end (lastIndex would be 2)
        val result = reconcileRestoredQueue(saved, savedIndex = 3, available)

        assertThat(result).isNotNull()
        assertThat(result!!.currentIndex).isEqualTo(0)
    }

    // ============ EMPTY RESULTS ============

    @Test
    fun `returns null when savedTrackIds is empty`() {
        val saved: List<Long> = emptyList()
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNull()
    }

    @Test
    fun `returns null when all saved tracks have been deleted`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(10),
            createFakeTrack(20),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 1, available)

        assertThat(result).isNull()
    }

    // ============ DUPLICATE TRACKS IN SAVED QUEUE ============

    @Test
    fun `preserves duplicate tracks in saved queue if track is queued twice`() {
        // Same track (ID 2) queued twice in the original session
        val saved = listOf(1L, 2L, 3L, 2L, 4L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
            createFakeTrack(4),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNotNull()
        // Both occurrences of track 2 should remain
        assertThat(result!!.tracks.map { it.id })
            .containsExactly(1L, 2L, 3L, 2L, 4L)
            .inOrder()
    }

    @Test
    fun `correctly remaps index through duplicates when current track has multiple occurrences`() {
        val saved = listOf(1L, 2L, 3L, 2L, 4L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
            createFakeTrack(4),
        )

        // Current was the second occurrence of track 2 (index 3 in saved)
        val result = reconcileRestoredQueue(saved, savedIndex = 3, available)

        assertThat(result).isNotNull()
        // Track at original index 3 (the 2nd occurrence of 2) is still at index 3
        assertThat(result!!.currentIndex).isEqualTo(3)
        assertThat(result.tracks[3].id).isEqualTo(2L)
    }

    @Test
    fun `both occurrences deleted falls back to index 0`() {
        val saved = listOf(1L, 2L, 3L, 2L, 4L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(3),
            createFakeTrack(4),
        )

        // Current was at index 3 (a duplicate occurrence of track 2, which is deleted)
        val result = reconcileRestoredQueue(saved, savedIndex = 3, available)

        assertThat(result).isNotNull()
        // Track 2 is gone entirely, fall back to index 0
        assertThat(result!!.currentIndex).isEqualTo(0)
        assertThat(result.tracks[0].id).isEqualTo(1L)
    }

    // ============ IRRELEVANT TRACKS IN AVAILABLE ============

    @Test
    fun `ignores tracks in availableTracks that were not in saved queue`() {
        val saved = listOf(1L, 2L, 3L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
            createFakeTrack(99), // Not in saved queue
            createFakeTrack(100), // Not in saved queue
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 1, available)

        assertThat(result).isNotNull()
        // Only the tracks from saved queue appear in result, regardless of what else
        // is in availableTracks
        assertThat(result!!.tracks.map { it.id })
            .containsExactly(1L, 2L, 3L)
            .inOrder()
        assertThat(result.tracks).hasSize(3)
    }

    // ============ COMPLEX SCENARIO ============

    @Test
    fun `handles complex scenario with deletions, reordering, and out-of-bounds index`() {
        // Saved (in old session): [5, 3, 1, 2, 4]
        // Current index: 10 (out of bounds)
        // Available now: [1, 2, 3, 4, 5, 99, 100]
        // Expected result: [5, 3, 1, 2, 4] (all survived, in saved order)
        // Expected currentIndex: 0 (out of bounds → fallback)

        val saved = listOf(5L, 3L, 1L, 2L, 4L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
            createFakeTrack(4),
            createFakeTrack(5),
            createFakeTrack(99),
            createFakeTrack(100),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 10, available)

        assertThat(result).isNotNull()
        assertThat(result!!.tracks.map { it.id })
            .containsExactly(5L, 3L, 1L, 2L, 4L)
            .inOrder()
        assertThat(result.currentIndex).isEqualTo(0)
    }

    @Test
    fun `handles deletion combined with saved-order reordering`() {
        // Saved (in old session): [5, 3, 1, 2, 4]
        // Available now: [1, 2, 3, 4] (track 5 deleted)
        // Current was track 5 (index 0, now deleted)
        // Expected result: [3, 1, 2, 4] in saved order
        // Expected currentIndex: 0 (track 5 was current and is deleted → fallback)

        val saved = listOf(5L, 3L, 1L, 2L, 4L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(2),
            createFakeTrack(3),
            createFakeTrack(4),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNotNull()
        assertThat(result!!.tracks.map { it.id })
            .containsExactly(3L, 1L, 2L, 4L)
            .inOrder()
        assertThat(result.currentIndex).isEqualTo(0)
    }

    @Test
    fun `remaps currentIndex correctly when earlier saved track is deleted`() {
        // Saved: [1, 2, 3, 4, 5]
        // Available: [1, 3, 4, 5] (2 deleted)
        // Current was index 4 (track 5)
        // In filtered list [1, 3, 4, 5], track 5 is at index 3
        val saved = listOf(1L, 2L, 3L, 4L, 5L)
        val available = listOf(
            createFakeTrack(1),
            createFakeTrack(3),
            createFakeTrack(4),
            createFakeTrack(5),
        )

        val result = reconcileRestoredQueue(saved, savedIndex = 4, available)

        assertThat(result).isNotNull()
        assertThat(result!!.currentIndex).isEqualTo(3)
        assertThat(result.tracks[3].id).isEqualTo(5L)
    }

    @Test
    fun `single track in saved and available`() {
        val saved = listOf(42L)
        val available = listOf(createFakeTrack(42))

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNotNull()
        assertThat(result!!.tracks).hasSize(1)
        assertThat(result.tracks[0].id).isEqualTo(42L)
        assertThat(result.currentIndex).isEqualTo(0)
    }

    @Test
    fun `single track in saved but deleted from available`() {
        val saved = listOf(42L)
        val available = listOf(createFakeTrack(99))

        val result = reconcileRestoredQueue(saved, savedIndex = 0, available)

        assertThat(result).isNull()
    }
}
