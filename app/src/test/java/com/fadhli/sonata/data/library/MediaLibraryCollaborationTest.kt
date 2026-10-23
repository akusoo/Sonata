package com.fadhli.sonata.data.library

import android.content.ContentUris
import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Covers artist derivation for collaboration tracks (3c-14 item 1): a track
 * tagged "A & B" appears under each of A and B instead of creating a combined
 * artist. Fixtures use realistic MediaStore `artistId` values: a combined tag
 * gets its own MediaStore id, which must NOT decide artist identity any more.
 */
class MediaLibraryCollaborationTest {

    @Before
    fun setUp() {
        // MediaLibraryRepository.kt's file-level initializer calls Uri.parse, which throws
        // "not mocked" on the plain JVM classpath; the same stubs MediaLibraryRepositoryMappingTest uses.
        mockkStatic(Uri::class)
        mockkStatic(ContentUris::class)
        every { Uri.parse(any()) } returns mockk<Uri>(relaxed = true)
        every { ContentUris.withAppendedId(any(), any()) } returns mockk<Uri>(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }

    // Daniel Caesar's own track, first album by title "Album B".
    private val soloDaniel = fakeTrack(
        id = 2, artist = "Daniel Caesar", artistId = 2, album = "Album B", albumId = 20,
        trackNumber = 1, durationMs = 240_000L,
    )

    // A collaboration with Other, on "Album A" (sorts before "Album B").
    private val collab = fakeTrack(
        id = 1, artist = "Daniel Caesar & Other", artistId = 1, album = "Album A", albumId = 10,
        trackNumber = 1, durationMs = 180_000L,
    )

    // ====== deriveArtists ======

    @Test
    fun `a collaboration track appears under each participating artist`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.map { it.name }).containsExactly("Daniel Caesar", "Other").inOrder()
    }

    @Test
    fun `no artist is named after the combined tag`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.map { it.name }).containsNoneOf("Daniel Caesar & Other", "Daniel Caesar & Other ")
    }

    @Test
    fun `collaboration track counts toward each artist's track count`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.first { it.name == "Daniel Caesar" }.trackCount).isEqualTo(2)
        assertThat(artists.first { it.name == "Other" }.trackCount).isEqualTo(1)
    }

    @Test
    fun `collaboration album counts toward each artist's album count`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        // Daniel: Album A (via the collab) and Album B. Other: Album A only.
        assertThat(artists.first { it.name == "Daniel Caesar" }.albumCount).isEqualTo(2)
        assertThat(artists.first { it.name == "Other" }.albumCount).isEqualTo(1)
    }

    @Test
    fun `collaboration track duration counts toward each artist's duration`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.first { it.name == "Daniel Caesar" }.durationMs).isEqualTo(420_000L)
        assertThat(artists.first { it.name == "Other" }.durationMs).isEqualTo(180_000L)
    }

    @Test
    fun `artist id is the synthetic id of the split name`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.map { it.id }).containsExactly(
            syntheticArtistId("Daniel Caesar"),
            syntheticArtistId("Other"),
        ).inOrder()
    }

    @Test
    fun `a collaborator's representative track can come from a collaboration track`() {
        val artists = deriveArtists(listOf(collab, soloDaniel))

        assertThat(artists.first { it.name == "Other" }.representativeTrackId).isEqualTo(collab.id)
    }

    @Test
    fun `same name under different MediaStore artist ids is one artist`() {
        // MediaStore can reassign ARTIST_ID; the name is the identity now.
        val first = fakeTrack(id = 1, artist = "Daniel Caesar", artistId = 2, album = "Album A", albumId = 10)
        val second = fakeTrack(id = 2, artist = "Daniel Caesar", artistId = 99, album = "Album A", albumId = 10)

        val artists = deriveArtists(listOf(first, second))

        assertThat(artists).hasSize(1)
        assertThat(artists.single().trackCount).isEqualTo(2)
    }

    @Test
    fun `spellings differing only by case merge into one artist`() {
        val lower = fakeTrack(id = 1, artist = "daniel caesar", artistId = 5, album = "Album A", albumId = 10)

        val artists = deriveArtists(listOf(soloDaniel, lower))

        assertThat(artists).hasSize(1)
        assertThat(artists.single().trackCount).isEqualTo(2)
        assertThat(artists.single().id).isEqualTo(syntheticArtistId("Daniel Caesar"))
    }

    @Test
    fun `blank and unknown artist tags become one Unknown artist`() {
        val blank = fakeTrack(id = 1, artist = "", artistId = 0, album = "Album A", albumId = 10)
        val unknown = fakeTrack(id = 2, artist = UNKNOWN_TAG, artistId = 0, album = "Album A", albumId = 10)

        val artists = deriveArtists(listOf(blank, unknown))

        assertThat(artists).hasSize(1)
        assertThat(artists.single().name).isEqualTo(UNKNOWN_TAG)
        assertThat(artists.single().trackCount).isEqualTo(2)
    }

    // ====== tracksOfArtist ======

    @Test
    fun `tracksOfArtist returns a collaboration track for each participant`() {
        val tracks = listOf(collab, soloDaniel)

        assertThat(tracksOfArtist(tracks, syntheticArtistId("Other")).map { it.id })
            .containsExactly(collab.id)
        assertThat(tracksOfArtist(tracks, syntheticArtistId("Daniel Caesar")).map { it.id })
            .containsExactly(collab.id, soloDaniel.id).inOrder()
    }

    @Test
    fun `tracksOfArtist finds the collaborator even when the MediaStore artist id is unrelated`() {
        // The collab's MediaStore artistId is 1, which must not matter for Other.
        val tracks = listOf(collab)

        assertThat(tracksOfArtist(tracks, syntheticArtistId("Other"))).containsExactly(collab)
    }

    @Test
    fun `tracksOfArtist has no entry for the combined tag`() {
        val tracks = listOf(collab, soloDaniel)

        assertThat(tracksOfArtist(tracks, syntheticArtistId("Daniel Caesar & Other"))).isEmpty()
    }

    private fun fakeTrack(
        id: Long,
        artist: String,
        artistId: Long,
        album: String = "Album",
        albumId: Long = 1L,
        trackNumber: Int? = 1,
        durationMs: Long = 180_000L,
    ): Track = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )
}
