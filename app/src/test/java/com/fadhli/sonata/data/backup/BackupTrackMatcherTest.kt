package com.fadhli.sonata.data.backup

import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [BackupTrackMatcher.match] (i99): pure, no Android types beyond the faked Uris in [libraryTrack].
 *
 * Per reference, first hit wins, in this order:
 * 1. same MediaStore id AND (normalized title equal OR file name equal);
 * 2. normalized title AND artist equal AND duration within 2 s, and exactly one such candidate;
 * 3. file name equal AND duration within 2 s, and exactly one such candidate;
 * otherwise not found (absent from the returned map).
 */
class BackupTrackMatcherTest {

    /** Matches [ref] against [library] and returns the matched track, or null when not found. */
    private fun matched(ref: BackupTrackRef, library: List<Track>): Track? =
        BackupTrackMatcher.match(listOf(ref), library)[ref.ref]

    private val sunspot = backupTrack("t1", 10L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3")

    // --- step 1: MediaStore id ----------------------------------------------------------------

    @Test
    fun `same MediaStore id and same title matches that track`() {
        val library = listOf(libraryTrack(10L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L))

        assertThat(matched(sunspot, library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `title comparison ignores case and repeated spaces`() {
        val ref = sunspot.copy(title = "  SUN   spot ")
        val library = listOf(libraryTrack(10L, "sun spot", artist = "Sample Artist", durationMs = 215_000L, fileName = "other.mp3"))

        assertThat(matched(ref, library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `same MediaStore id and same file name matches even when the title was renamed`() {
        val library = listOf(libraryTrack(10L, "Renamed Later", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3"))

        assertThat(matched(sunspot, library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `id collision with a different song falls back to title, artist and duration`() {
        // Id 10 on this phone is a different song. The real Sunspot is at id 20 and must be found by its tags.
        val library = listOf(
            libraryTrack(10L, "Other Song", artist = "Someone Else", durationMs = 99_000L, fileName = "Other Song.mp3"),
            libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "a.mp3"),
        )

        assertThat(matched(sunspot, library)).isSameInstanceAs(library[1])
    }

    @Test
    fun `id collision with nothing to fall back on is not found`() {
        val library = listOf(libraryTrack(10L, "Other Song", artist = "Someone Else", durationMs = 99_000L, fileName = "Other Song.mp3"))

        assertThat(matched(sunspot, library)).isNull()
    }

    @Test
    fun `an id match is used before a title and artist match to another track`() {
        val library = listOf(
            libraryTrack(10L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3"),
            libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "copy.mp3"),
        )

        assertThat(matched(sunspot, library)).isSameInstanceAs(library[0])
    }

    // --- step 2: title, artist and duration ----------------------------------------------------

    @Test
    fun `same title and artist with a different id matches when the duration is within two seconds`() {
        val library = listOf(libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 215_900L, fileName = "other.mp3"))

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `a duration exactly two seconds apart still matches`() {
        val library = listOf(libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 217_000L, fileName = "other.mp3"))

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `a duration more than two seconds apart does not match by title and artist`() {
        val library = listOf(libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 217_001L, fileName = "other.mp3"))

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isNull()
    }

    @Test
    fun `two identical title and artist candidates are not matched`() {
        val library = listOf(
            libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "a.mp3"),
            libraryTrack(21L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "b.mp3"),
        )

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isNull()
    }

    @Test
    fun `a title and artist candidate outside the duration window does not count against the one inside it`() {
        val library = listOf(
            libraryTrack(20L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "a.mp3"),
            libraryTrack(21L, "Sunspot", artist = "Sample Artist", durationMs = 260_000L, fileName = "b.mp3"),
        )

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `a different artist is not a title and artist match`() {
        val library = listOf(libraryTrack(20L, "Sunspot", artist = "Other Artist", durationMs = 215_000L, fileName = "a.mp3"))

        assertThat(matched(sunspot.copy(mediaStoreId = 99L), library)).isNull()
    }

    // --- step 3: file name and duration ---------------------------------------------------------

    @Test
    fun `same file name and duration within two seconds matches when it is the only candidate`() {
        val ref = backupTrack("t1", 99L, "Old Name", artist = "Old Artist", durationMs = 180_000L, fileName = "song.mp3")
        val library = listOf(libraryTrack(30L, "New Name", artist = "New Artist", durationMs = 181_000L, fileName = "song.mp3"))

        assertThat(matched(ref, library)).isSameInstanceAs(library[0])
    }

    @Test
    fun `same file name with a duration more than two seconds apart does not match`() {
        val ref = backupTrack("t1", 99L, "Old Name", artist = "Old Artist", durationMs = 180_000L, fileName = "song.mp3")
        val library = listOf(libraryTrack(30L, "New Name", artist = "New Artist", durationMs = 183_000L, fileName = "song.mp3"))

        assertThat(matched(ref, library)).isNull()
    }

    @Test
    fun `two file name candidates within the duration window are not matched`() {
        val ref = backupTrack("t1", 99L, "Old Name", artist = "Old Artist", durationMs = 180_000L, fileName = "song.mp3")
        val library = listOf(
            libraryTrack(30L, "New Name", artist = "New Artist", durationMs = 181_000L, fileName = "song.mp3"),
            libraryTrack(31L, "Newer Name", artist = "Newer Artist", durationMs = 181_500L, fileName = "song.mp3"),
        )

        assertThat(matched(ref, library)).isNull()
    }

    // --- nothing matches, and batch behaviour -----------------------------------------------------

    @Test
    fun `no matching rule leaves the reference out of the result`() {
        val library = listOf(libraryTrack(40L, "Unrelated", artist = "Nobody", durationMs = 10_000L, fileName = "x.mp3"))

        assertThat(matched(sunspot, library)).isNull()
    }

    @Test
    fun `an empty library matches nothing`() {
        assertThat(BackupTrackMatcher.match(listOf(sunspot), emptyList())).isEmpty()
    }

    @Test
    fun `each reference is resolved on its own, so one miss does not drop the others`() {
        val found = sunspot
        val missing = backupTrack("t2", 77L, "Missing", artist = "Nobody", durationMs = 1_000L, fileName = "Missing.mp3")
        val library = listOf(libraryTrack(10L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3"))

        val result = BackupTrackMatcher.match(listOf(found, missing), library)

        assertThat(result.keys).containsExactly("t1")
        assertThat(result["t1"]).isSameInstanceAs(library[0])
    }
}
