package com.fadhli.sonata.data.library

import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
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
 * Covers the pure logic in [MediaLibraryRepository]'s companion helpers:
 * cursor-row -> [Track] mapping, track-number decoding, and Album/Artist
 * grouping. None of this touches a real [android.content.ContentResolver],
 * so it runs as a plain JVM unit test.
 */
class MediaLibraryRepositoryMappingTest {

    @Before
    fun setUp() {
        // Uri.parse / ContentUris.withAppendedId are real Android methods that
        // throw "not mocked" on the JVM unit-test classpath (no Robolectric in
        // this project's test stack) — stub them so the URIs built during
        // mapping are simple, inspectable fakes instead of crashing.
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

    @Test
    fun `toTrack maps every projected column`() {
        val cursor = cursorRow(
            id = 42L,
            title = "Sunspot",
            artist = "Warp",
            artistId = 7L,
            album = "Waves",
            albumId = 3L,
            durationMs = 215_000L,
            rawTrack = 2004, // disc 2, track 4
            dateAddedSeconds = 1_700_000_000L,
        )
        val columns = TrackColumns(cursor)

        val track = cursor.toTrack(columns)

        assertThat(track.id).isEqualTo(42L)
        assertThat(track.title).isEqualTo("Sunspot")
        assertThat(track.artist).isEqualTo("Warp")
        assertThat(track.artistId).isEqualTo(7L)
        assertThat(track.album).isEqualTo("Waves")
        assertThat(track.albumId).isEqualTo(3L)
        assertThat(track.durationMs).isEqualTo(215_000L)
        assertThat(track.trackNumber).isEqualTo(4)
        assertThat(track.dateAddedSeconds).isEqualTo(1_700_000_000L)
    }

    @Test
    fun `toTrack falls back to Unknown for null tag columns`() {
        val cursor = cursorRow(
            id = 1L,
            title = null,
            artist = null,
            artistId = 0L,
            album = null,
            albumId = 0L,
            durationMs = 0L,
            rawTrack = 0,
            dateAddedSeconds = 0L,
        )
        val columns = TrackColumns(cursor)

        val track = cursor.toTrack(columns)

        assertThat(track.title).isEqualTo(UNKNOWN_TAG)
        assertThat(track.artist).isEqualTo(UNKNOWN_TAG)
        assertThat(track.album).isEqualTo(UNKNOWN_TAG)
        assertThat(track.trackNumber).isNull()
    }

    @Test
    fun `trackNumberFrom strips disc prefix`() {
        assertThat(trackNumberFrom(2004)).isEqualTo(4)
        assertThat(trackNumberFrom(12)).isEqualTo(12)
        assertThat(trackNumberFrom(0)).isNull()
        assertThat(trackNumberFrom(-1)).isNull()
        // A disc number with no track number tagged.
        assertThat(trackNumberFrom(3000)).isNull()
    }

    @Test
    fun `deriveAlbums groups tracks by album id and sorts by title`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "B-side", artist = "Artist A", artistId = 1, album = "Zebra", albumId = 10),
            fakeTrack(id = 2, title = "A-side", artist = "Artist A", artistId = 1, album = "Zebra", albumId = 10),
            fakeTrack(id = 3, title = "Intro", artist = "Artist B", artistId = 2, album = "Alpha", albumId = 20),
        )

        val albums = deriveAlbums(tracks)

        assertThat(albums).hasSize(2)
        assertThat(albums.map { it.title }).containsExactly("Alpha", "Zebra").inOrder()
        val zebra = albums.first { it.id == 10L }
        assertThat(zebra.trackCount).isEqualTo(2)
        assertThat(zebra.artist).isEqualTo("Artist A")
        assertThat(zebra.artistId).isEqualTo(1L)
    }

    @Test
    fun `deriveArtists groups tracks by artist id and counts distinct albums`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "One", artist = "Artist A", artistId = 1, album = "Album 1", albumId = 10),
            fakeTrack(id = 2, title = "Two", artist = "Artist A", artistId = 1, album = "Album 2", albumId = 11),
            fakeTrack(id = 3, title = "Three", artist = "Artist B", artistId = 2, album = "Album 3", albumId = 12),
        )

        val artists = deriveArtists(tracks)

        assertThat(artists).hasSize(2)
        val artistA = artists.first { it.id == 1L }
        assertThat(artistA.name).isEqualTo("Artist A")
        assertThat(artistA.trackCount).isEqualTo(2)
        assertThat(artistA.albumCount).isEqualTo(2)
    }

    @Test
    fun `albumArtUriFor delegates to ContentUris with the album id`() {
        val uri = albumArtUriFor(99L)

        assertThat(uri.toString()).isEqualTo("id:99")
    }

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }

    private fun fakeTrack(
        id: Long,
        title: String,
        artist: String,
        artistId: Long,
        album: String,
        albumId: Long,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:$albumId"),
    )

    private fun cursorRow(
        id: Long,
        title: String?,
        artist: String?,
        artistId: Long,
        album: String?,
        albumId: Long,
        durationMs: Long,
        rawTrack: Int,
        dateAddedSeconds: Long,
    ): Cursor {
        val cursor = mockk<Cursor>()
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID) } returns 0
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE) } returns 1
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST) } returns 2
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID) } returns 3
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM) } returns 4
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID) } returns 5
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION) } returns 6
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK) } returns 7
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED) } returns 8

        every { cursor.getLong(0) } returns id
        every { cursor.getString(1) } returns title
        every { cursor.getString(2) } returns artist
        every { cursor.getLong(3) } returns artistId
        every { cursor.getString(4) } returns album
        every { cursor.getLong(5) } returns albumId
        every { cursor.getLong(6) } returns durationMs
        every { cursor.getInt(7) } returns rawTrack
        every { cursor.getLong(8) } returns dateAddedSeconds

        return cursor
    }
}
