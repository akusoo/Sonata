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
import io.mockk.verify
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
            year = 2023,
        )
        val columns = TrackColumns(cursor, sdkInt = 29)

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
        assertThat(track.year).isEqualTo(2023)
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
            year = 0,
        )
        val columns = TrackColumns(cursor, sdkInt = 29)

        val track = cursor.toTrack(columns)

        assertThat(track.title).isEqualTo(UNKNOWN_TAG)
        assertThat(track.artist).isEqualTo(UNKNOWN_TAG)
        assertThat(track.album).isEqualTo(UNKNOWN_TAG)
        assertThat(track.trackNumber).isNull()
        assertThat(track.year).isNull()
    }

    // ---- folder column per SDK level (i50-a)

    @Test
    fun `toTrack reads the folder from RELATIVE_PATH on API 29 and later`() {
        // DATA deliberately points somewhere else: a DATA-based read would produce "Other/".
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Music/Rec/", data = "/storage/emulated/0/Other/a.mp3",
        )

        val track29 = cursor.toTrack(TrackColumns(cursor, sdkInt = 29))
        val track36 = cursor.toTrack(TrackColumns(cursor, sdkInt = 36))

        assertThat(track29.folder).isEqualTo("Music/Rec/")
        assertThat(track36.folder).isEqualTo("Music/Rec/")
    }

    @Test
    fun `toTrack reads DATA on API 26 to 28 and normalizes it to a folder key`() {
        // RELATIVE_PATH deliberately differs: a RELATIVE_PATH-based read would produce "Wrong/".
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Wrong/", data = "/storage/1A2B-3C4D/Music/Rec/a.mp3",
        )

        val track26 = cursor.toTrack(TrackColumns(cursor, sdkInt = 26))
        val track28 = cursor.toTrack(TrackColumns(cursor, sdkInt = 28))

        assertThat(track26.folder).isEqualTo("Music/Rec/")
        assertThat(track28.folder).isEqualTo("Music/Rec/")
        verify(exactly = 0) { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH) }
    }

    @Test
    fun `toTrack folder is empty when the folder column is null`() {
        val cursor29 = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = null,
        )
        val cursor28 = cursorRow(
            id = 2L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            data = null,
        )

        assertThat(cursor29.toTrack(TrackColumns(cursor29, sdkInt = 29)).folder).isEqualTo("")
        assertThat(cursor28.toTrack(TrackColumns(cursor28, sdkInt = 28)).folder).isEqualTo("")
    }

    @Test
    fun `trackProjection on API 29 and later asks for RELATIVE_PATH and DATA`() {
        // i55-a: DATA stays in the projection on every level, because export writes it as the absolute path.
        val projection = trackProjection(29).toList()

        assertThat(projection).contains(MediaStore.Audio.Media.RELATIVE_PATH)
        assertThat(projection).contains(MediaStore.Audio.Media.DATA)
    }

    @Test
    fun `trackProjection on API 26 to 28 asks for DATA and not RELATIVE_PATH`() {
        for (sdk in listOf(26, 28)) {
            val projection = trackProjection(sdk).toList()

            assertThat(projection).contains(MediaStore.Audio.Media.DATA)
            assertThat(projection).doesNotContain(MediaStore.Audio.Media.RELATIVE_PATH)
        }
    }

    @Test
    fun `trackProjection keeps every base column on both API levels`() {
        val base = listOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
        )

        assertThat(trackProjection(26).toList()).containsAtLeastElementsIn(base)
        assertThat(trackProjection(29).toList()).containsAtLeastElementsIn(base)
    }

    // ---- file identity (fileName from DISPLAY_NAME, dataPath from DATA) and the single projection (i55-a)

    @Test
    fun `trackProjection asks for DISPLAY_NAME on every API level`() {
        for (sdk in listOf(26, 28, 29, 36)) {
            assertThat(trackProjection(sdk).toList()).contains(MediaStore.Audio.Media.DISPLAY_NAME)
        }
    }

    @Test
    fun `toTrack maps DISPLAY_NAME to fileName on API 26 and later`() {
        val cursor = cursorRow(
            id = 1L, title = "Sunspot", artist = "Warp", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Music/", data = "/storage/emulated/0/Music/Sunspot.mp3",
            displayName = "Sunspot.mp3",
        )

        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 26)).fileName).isEqualTo("Sunspot.mp3")
        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 29)).fileName).isEqualTo("Sunspot.mp3")
    }

    @Test
    fun `toTrack fileName is empty when DISPLAY_NAME is null`() {
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Music/", data = "/storage/emulated/0/Music/t.mp3", displayName = null,
        )

        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 29)).fileName).isEqualTo("")
    }

    @Test
    fun `toTrack keeps DATA verbatim as dataPath on API 29 and later`() {
        // A removable-volume path: not normalized, and not replaced by folder + file name.
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Music/Rec/", data = "/storage/1A2B-3C4D/Music/Rec/a.mp3", displayName = "a.mp3",
        )

        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 29)).dataPath)
            .isEqualTo("/storage/1A2B-3C4D/Music/Rec/a.mp3")
    }

    @Test
    fun `toTrack keeps DATA verbatim as dataPath on API 26 to 28 too`() {
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = null, data = "/storage/emulated/0/Music/Rec/a.mp3", displayName = "a.mp3",
        )

        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 26)).dataPath)
            .isEqualTo("/storage/emulated/0/Music/Rec/a.mp3")
    }

    @Test
    fun `toTrack dataPath is empty when DATA is null`() {
        val cursor = cursorRow(
            id = 1L, title = "t", artist = "a", artistId = 1L, album = "al", albumId = 1L,
            durationMs = 60_000L, rawTrack = 0, dateAddedSeconds = 0L, year = 0,
            relativePath = "Music/", data = null, displayName = "t.mp3",
        )

        assertThat(cursor.toTrack(TrackColumns(cursor, sdkInt = 29)).dataPath).isEqualTo("")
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
    fun `yearOrNull keeps positive years`() {
        assertThat(yearOrNull(2023)).isEqualTo(2023)
        assertThat(yearOrNull(1999)).isEqualTo(1999)
        assertThat(yearOrNull(1)).isEqualTo(1)
    }

    @Test
    fun `yearOrNull converts zero to null`() {
        assertThat(yearOrNull(0)).isNull()
    }

    @Test
    fun `yearOrNull converts negative to null`() {
        assertThat(yearOrNull(-1)).isNull()
        assertThat(yearOrNull(-2023)).isNull()
    }

    @Test
    fun `deriveAlbums groups tracks by album id and sorts by title`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "B-side", artist = "Artist A", artistId = 1, album = "Zebra", albumId = 10, trackNumber = 2),
            fakeTrack(id = 2, title = "A-side", artist = "Artist A", artistId = 1, album = "Zebra", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, title = "Intro", artist = "Artist B", artistId = 2, album = "Alpha", albumId = 20, trackNumber = 1),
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
    fun `deriveAlbums calculates duration as sum of track durations`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, durationMs = 180_000L),
            fakeTrack(id = 2, album = "Album A", albumId = 10, durationMs = 240_000L),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        assertThat(album.durationMs).isEqualTo(420_000L)
    }

    @Test
    fun `deriveAlbums selects representative track with lowest track number`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, trackNumber = 3),
            fakeTrack(id = 2, album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 3, album = "Album A", albumId = 10, trackNumber = 2),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        assertThat(album.representativeTrackId).isEqualTo(2L)
    }

    @Test
    fun `deriveAlbums uses track title for tie-breaking lowest track number`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "B Track", album = "Album A", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "A Track", album = "Album A", albumId = 10, trackNumber = 1),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        // "A Track" comes before "B Track", so id 2 is representative
        assertThat(album.representativeTrackId).isEqualTo(2L)
    }

    @Test
    fun `deriveAlbums calculates year as most common among tracks`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, year = 2020),
            fakeTrack(id = 2, album = "Album A", albumId = 10, year = 2020),
            fakeTrack(id = 3, album = "Album A", albumId = 10, year = 2021),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        // 2020 appears twice, 2021 appears once, so 2020 is most common
        assertThat(album.year).isEqualTo(2020)
    }

    @Test
    fun `deriveAlbums breaks year ties with earliest`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, year = 2021),
            fakeTrack(id = 2, album = "Album A", albumId = 10, year = 2020),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        // Both years appear once, so pick the earliest: 2020
        assertThat(album.year).isEqualTo(2020)
    }

    @Test
    fun `deriveAlbums returns null year if no tracks have year`() {
        val tracks = listOf(
            fakeTrack(id = 1, album = "Album A", albumId = 10, year = null),
            fakeTrack(id = 2, album = "Album A", albumId = 10, year = null),
        )

        val albums = deriveAlbums(tracks)

        val album = albums.first()
        assertThat(album.year).isNull()
    }

    @Test
    fun `deriveArtists groups tracks by artist name and counts distinct albums`() {
        val tracks = listOf(
            fakeTrack(id = 1, title = "One", artist = "Artist A", artistId = 1, album = "Album 1", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, title = "Two", artist = "Artist A", artistId = 1, album = "Album 2", albumId = 11, trackNumber = 1),
            fakeTrack(id = 3, title = "Three", artist = "Artist B", artistId = 2, album = "Album 3", albumId = 12, trackNumber = 1),
        )

        val artists = deriveArtists(tracks)

        assertThat(artists).hasSize(2)
        val artistA = artists.first { it.id == syntheticArtistId("Artist A") }
        assertThat(artistA.name).isEqualTo("Artist A")
        assertThat(artistA.trackCount).isEqualTo(2)
        assertThat(artistA.albumCount).isEqualTo(2)
    }

    @Test
    fun `deriveArtists calculates duration as sum of all track durations`() {
        val tracks = listOf(
            fakeTrack(id = 1, artist = "Artist A", artistId = 1, durationMs = 180_000L),
            fakeTrack(id = 2, artist = "Artist A", artistId = 1, durationMs = 240_000L),
            fakeTrack(id = 3, artist = "Artist A", artistId = 1, durationMs = 120_000L),
        )

        val artists = deriveArtists(tracks)

        val artist = artists.first()
        assertThat(artist.durationMs).isEqualTo(540_000L)
    }

    @Test
    fun `deriveArtists selects representative track from first album by title`() {
        val tracks = listOf(
            // First album alphabetically: "Album A"
            fakeTrack(id = 1, artist = "Artist A", artistId = 1, album = "Album A", albumId = 10, trackNumber = 2),
            fakeTrack(id = 2, artist = "Artist A", artistId = 1, album = "Album A", albumId = 10, trackNumber = 1),
            // Second album alphabetically: "Album B"
            fakeTrack(id = 3, artist = "Artist A", artistId = 1, album = "Album B", albumId = 20, trackNumber = 1),
        )

        val artists = deriveArtists(tracks)

        val artist = artists.first()
        // Representative should be from "Album A" (first), lowest track number = id 2
        assertThat(artist.representativeTrackId).isEqualTo(2L)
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
        year: Int = 0,
        relativePath: String? = null,
        data: String? = null,
        displayName: String? = null,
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
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR) } returns 9

        every { cursor.getLong(0) } returns id
        every { cursor.getString(1) } returns title
        every { cursor.getString(2) } returns artist
        every { cursor.getLong(3) } returns artistId
        every { cursor.getString(4) } returns album
        every { cursor.getLong(5) } returns albumId
        every { cursor.getLong(6) } returns durationMs
        every { cursor.getInt(7) } returns rawTrack
        every { cursor.getLong(8) } returns dateAddedSeconds
        every { cursor.getInt(9) } returns year

        // Folder columns (i50-a): both are stubbed so either SDK branch can resolve its own.
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH) } returns 10
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA) } returns 11
        every { cursor.getString(10) } returns relativePath
        every { cursor.getString(11) } returns data

        // GENRE (i54-a, API 30+): present but untagged here, so SDK 30+ calls resolve it.
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.GENRE) } returns 12
        every { cursor.getString(12) } returns null

        // DISPLAY_NAME (i55-a, every API level): the file name the M3U identity uses.
        every { cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME) } returns 13
        every { cursor.getString(13) } returns displayName

        return cursor
    }
}
