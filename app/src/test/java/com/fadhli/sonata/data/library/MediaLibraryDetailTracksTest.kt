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
 * Tests the track-filtering and sorting logic for album/artist detail screens:
 * [tracksOfAlbum] and [tracksOfArtist].
 */
class MediaLibraryDetailTracksTest {

    @Before
    fun setUp() {
        // Uri.parse / ContentUris.withAppendedId are real Android methods that
        // throw "not mocked" on the JVM unit-test classpath — stub them.
        mockkStatic(Uri::class)
        mockkStatic(ContentUris::class)
        every { Uri.parse(any()) } returns fakeUri("base")
        every { ContentUris.withAppendedId(any(), any()) } answers {
            val id = secondArg<Long>()
            fakeUri("id:$id")
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }

    // ====== tracksOfAlbum ======

    @Test
    fun `tracksOfAlbum filters by albumId`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, album = "Album B", albumId = 20, trackNumber = 1),
            fakeTrack(id = 3, album = "Album A", albumId = 10, trackNumber = 2),
        )

        val result = tracksOfAlbum(tracks, albumId = 10)

        assertThat(result).hasSize(2)
        assertThat(result.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test
    fun `tracksOfAlbum returns empty for unknown albumId`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10),
        )

        val result = tracksOfAlbum(tracks, albumId = 999)

        assertThat(result).isEmpty()
    }

    @Test
    fun `tracksOfAlbum returns empty for empty input`() {
        val result = tracksOfAlbum(emptyList(), albumId = 10)

        assertThat(result).isEmpty()
    }

    @Test
    fun `tracksOfAlbum sorts by trackNumber ascending`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, trackNumber = 3),
            fakeTrack(id = 2, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, album = "Album A", albumId = 10, trackNumber = 2),
        )

        val result = tracksOfAlbum(tracks, albumId = 10)

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `tracksOfAlbum sorts null trackNumbers last`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, trackNumber = 2),
            fakeTrack(id = 2, album = "Album A", albumId = 10, trackNumber = null),
            fakeTrack(id = 3, album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfAlbum(tracks, albumId = 10)

        assertThat(result.map { it.id }).containsExactly(3L, 1L, 2L).inOrder()
    }

    @Test
    fun `tracksOfAlbum breaks trackNumber ties by case-insensitive title`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "Zebra", album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "alpha", album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, title = "Beta", album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfAlbum(tracks, albumId = 10)

        // Case-insensitive sort: alpha < Beta < Zebra
        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `tracksOfAlbum breaks title ties by id`() {
        val tracks = listOf(
            fakeTrack(id = 5, title = "Same Title", album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "Same Title", album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 8, title = "Same Title", album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfAlbum(tracks, albumId = 10)

        // Sorted by id when track number and title are the same
        assertThat(result.map { it.id }).containsExactly(2L, 5L, 8L).inOrder()
    }

    @Test
    fun `tracksOfAlbum order matches REPRESENTATIVE_TRACK_ORDER`() {
        // The handoff specifies that the order must agree with REPRESENTATIVE_TRACK_ORDER
        // so the album's representative track is always first.
        val tracks = listOf(
            fakeTrack(id = 10, title = "B", album = "Album A", albumId = 1, trackNumber = 2),
            fakeTrack(id = 3, title = "A", album = "Album A", albumId = 1, trackNumber = 2),
            fakeTrack(id = 1, title = "A", album = "Album A", albumId = 1, trackNumber = 1),
        )

        val result = tracksOfAlbum(tracks, albumId = 1)

        // Track number 1 is lowest, so id 1 is representative and should be first
        assertThat(result.first().id).isEqualTo(1L)
    }

    // ====== tracksOfArtist ======

    @Test
    fun `tracksOfArtist filters by the artist identity, not the MediaStore artistId`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Album 1", albumId = 100),
            fakeTrack(id = 2, artist = "Artist B", artistId = 20, album = "Album 2", albumId = 200),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Album 1", albumId = 100),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        assertThat(result).hasSize(2)
        assertThat(result.map { it.id }).containsExactly(1L, 3L)
    }

    @Test
    fun `tracksOfArtist returns empty for unknown artistId`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Nobody"))

        assertThat(result).isEmpty()
    }

    @Test
    fun `tracksOfArtist returns empty for empty input`() {
        val result = tracksOfArtist(emptyList(), syntheticArtistId("Artist A"))

        assertThat(result).isEmpty()
    }

    @Test
    fun `tracksOfArtist groups by album`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Album B", albumId = 20, trackNumber = 1),
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Album C", albumId = 30, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        // All tracks should be present, but grouped by album
        assertThat(result.map { it.albumId }).containsExactly(10L, 20L, 30L).inOrder()
    }

    @Test
    fun `tracksOfArtist sorts albums by title case-insensitively`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "zebra", albumId = 30, trackNumber = 1),
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Alpha", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Beta", albumId = 20, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        // Albums sorted case-insensitively: Alpha < Beta < zebra
        assertThat(result.map { it.albumId }).containsExactly(10L, 20L, 30L).inOrder()
    }

    @Test
    fun `tracksOfArtist breaks album title ties by albumId`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Same Title", albumId = 30, trackNumber = 1),
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Same Title", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Same Title", albumId = 20, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        // When album titles are the same, sort by albumId
        val albumIds = result.map { it.albumId }
        assertThat(albumIds).containsExactly(10L, 20L, 30L).inOrder()
    }

    @Test
    fun `tracksOfArtist sorts within album by trackNumber`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 3),
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 2),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `tracksOfArtist sorts within album with null trackNumbers last`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 2),
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = null),
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        assertThat(result.map { it.id }).containsExactly(3L, 1L, 2L).inOrder()
    }

    @Test
    fun `tracksOfArtist breaks trackNumber ties by case-insensitive title within album`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "Zebra", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "alpha", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, title = "Beta", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        // Case-insensitive: alpha < Beta < Zebra
        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `tracksOfArtist breaks title ties by id within album`() {
        val tracks = listOf(
            fakeTrack(id = 5, title = "Same", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "Same", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 8, title = "Same", artist = "Artist A", artistId = 10, album = "Album A", albumId = 10, trackNumber = 1),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        assertThat(result.map { it.id }).containsExactly(2L, 5L, 8L).inOrder()
    }

    @Test
    fun `tracksOfArtist with multiple albums groups and sorts correctly`() {
        val tracks = listOf(
            // Album B, track 2
            fakeTrack(id = 1, artist = "Artist A", artistId = 10, album = "Beta", albumId = 20, trackNumber = 2),
            // Album A, track 1
            fakeTrack(id = 2, artist = "Artist A", artistId = 10, album = "Alpha", albumId = 10, trackNumber = 1),
            // Album B, track 1
            fakeTrack(id = 3, artist = "Artist A", artistId = 10, album = "Beta", albumId = 20, trackNumber = 1),
            // Album A, track 2
            fakeTrack(id = 4, artist = "Artist A", artistId = 10, album = "Alpha", albumId = 10, trackNumber = 2),
        )

        val result = tracksOfArtist(tracks, syntheticArtistId("Artist A"))

        // Expected: Album A (track 1, then track 2), Album B (track 1, then track 2)
        assertThat(result.map { it.id }).containsExactly(2L, 4L, 3L, 1L).inOrder()
    }

    // Helper functions (same as in MediaLibraryRepositoryMappingTest)

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }

    private fun fakeTrack(
        id: Long,
        title: String = "Test Track",
        artist: String = "Test Artist",
        artistId: Long = 1L,
        album: String = "Test Album",
        albumId: Long = 1L,
        durationMs: Long = 180_000L,
        trackNumber: Int? = null,
        year: Int? = null,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:$albumId"),
        year = year,
    )
}
