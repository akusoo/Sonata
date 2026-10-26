package com.fadhli.sonata.data.library

import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The genre read inside the one track query (i54-a Part 1):
 * - [trackProjection] asks for `MediaStore.Audio.Media.GENRE` on API 30+ only (the column does not exist below).
 * - [toTrack] sets `Track.genre` from that column on API 30+, and from the API 26-29 legacy map on 26-29,
 *   always normalized through [normalizeGenre].
 *
 * Plain JVM. The cursor is a mock that serves exactly the columns of the SDK level under test, so a read of a
 * column that level does not have fails the test.
 */
class GenreColumnTest {

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk<Uri>(relaxed = true)
        mockkStatic(ContentUris::class)
        every { ContentUris.withAppendedId(any(), any()) } returns mockk<Uri>(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }

    // ---- projection per SDK level

    @Test
    fun `trackProjection on API 30 and later includes GENRE`() {
        for (sdk in listOf(30, 33, 36)) {
            assertThat(trackProjection(sdk).toList()).contains(MediaStore.Audio.Media.GENRE)
        }
    }

    @Test
    fun `trackProjection below API 30 leaves GENRE out`() {
        for (sdk in listOf(26, 28, 29)) {
            assertThat(trackProjection(sdk).toList()).doesNotContain(MediaStore.Audio.Media.GENRE)
        }
    }

    @Test
    fun `trackProjection adds only GENRE for API 30 over API 29`() {
        // One query on every level: the genre column is the only addition at 30, the folder column stays.
        val before = trackProjection(29).toList()
        val after = trackProjection(30).toList()

        assertThat(after - before).containsExactly(MediaStore.Audio.Media.GENRE)
    }

    // ---- toTrack on API 30 and later: the GENRE column

    @Test
    fun `toTrack on API 30 and later reads the raw GENRE column and normalizes it`() {
        val cursor = trackCursor(sdkInt = 30, id = 1L, genre = "(17)")

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 30))

        assertThat(track.genre).isEqualTo("Rock")
    }

    @Test
    fun `toTrack on API 36 keeps a plain genre name`() {
        val cursor = trackCursor(sdkInt = 36, id = 1L, genre = "Jazz")

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 36))

        assertThat(track.genre).isEqualTo("Jazz")
    }

    @Test
    fun `toTrack on API 30 and later gives a null genre for an untagged or Unknown track`() {
        val untagged = trackCursor(sdkInt = 30, id = 1L, genre = null)
        val unknown = trackCursor(sdkInt = 30, id = 2L, genre = "<unknown>")

        assertThat(untagged.toTrack(TrackColumns(untagged, sdkInt = 30)).genre).isNull()
        assertThat(unknown.toTrack(TrackColumns(unknown, sdkInt = 30)).genre).isNull()
    }

    // ---- toTrack on API 26 to 29: the legacy map, no GENRE column

    @Test
    fun `toTrack on API 26 to 29 never reads a GENRE column`() {
        // The cursor has no GENRE column at this level: asking for one throws in the fake.
        val cursor = trackCursor(sdkInt = 29, id = 1L)

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 29), legacyGenres = emptyMap())

        assertThat(track.genre).isNull()
    }

    @Test
    fun `toTrack on API 26 to 29 takes the genre from the legacy map by track id`() {
        val cursor = trackCursor(sdkInt = 26, id = 7L)
        val legacy = mapOf(7L to "(4)Eurodance")

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 26), legacy)

        assertThat(track.genre).isEqualTo("Eurodance")
    }

    @Test
    fun `toTrack on API 26 to 29 gives a null genre for a track missing from the legacy map`() {
        val cursor = trackCursor(sdkInt = 28, id = 8L)
        val legacy = mapOf(7L to "(4)Eurodance")

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 28), legacy)

        assertThat(track.genre).isNull()
    }

    @Test
    fun `toTrack on API 26 to 29 normalizes a numeric legacy name`() {
        val cursor = trackCursor(sdkInt = 29, id = 3L)
        val legacy = mapOf(3L to "17")

        val track = cursor.toTrack(TrackColumns(cursor, sdkInt = 29), legacy)

        assertThat(track.genre).isEqualTo("Rock")
    }

    // ---- fake row cursor

    /**
     * A cursor over one track row, with exactly the columns the SDK level reads: the base columns, DISPLAY_NAME
     * and DATA (every level, i55-a), RELATIVE_PATH on API 29+, and GENRE only on API 30+. Any other column name
     * throws, as a real cursor does.
     */
    @Suppress("DEPRECATION") // DATA is read on every level since i55-a.
    private fun trackCursor(sdkInt: Int, id: Long, genre: String? = null): Cursor {
        val values = linkedMapOf<String, Any?>(
            MediaStore.Audio.Media._ID to id,
            MediaStore.Audio.Media.TITLE to "Track $id",
            MediaStore.Audio.Media.ARTIST to "Artist",
            MediaStore.Audio.Media.ARTIST_ID to 1L,
            MediaStore.Audio.Media.ALBUM to "Album",
            MediaStore.Audio.Media.ALBUM_ID to 1L,
            MediaStore.Audio.Media.DURATION to 180_000L,
            MediaStore.Audio.Media.TRACK to 0,
            MediaStore.Audio.Media.DATE_ADDED to 0L,
            MediaStore.Audio.Media.YEAR to 0,
        )
        values[MediaStore.Audio.Media.DISPLAY_NAME] = "track.mp3"
        values[MediaStore.Audio.Media.DATA] = "/storage/emulated/0/Music/track.mp3"
        if (sdkInt >= 29) values[MediaStore.Audio.Media.RELATIVE_PATH] = "Music/"
        if (sdkInt >= 30) values[MediaStore.Audio.Media.GENRE] = genre
        return rowCursor(values)
    }

    private fun rowCursor(values: Map<String, Any?>): Cursor {
        val names = values.keys.toList()
        return mockk<Cursor>(relaxed = true) {
            every { getColumnIndexOrThrow(any()) } answers {
                val name = firstArg<String>()
                names.indexOf(name).also { check(it >= 0) { "no column $name" } }
            }
            every { getColumnIndex(any()) } answers { names.indexOf(firstArg<String>()) }
            every { getLong(any()) } answers { (values[names[firstArg<Int>()]] as Number).toLong() }
            every { getInt(any()) } answers { (values[names[firstArg<Int>()]] as Number).toInt() }
            every { getString(any()) } answers { values[names[firstArg<Int>()]] as String? }
            every { isNull(any<Int>()) } answers { values[names[firstArg<Int>()]] == null }
        }
    }
}
