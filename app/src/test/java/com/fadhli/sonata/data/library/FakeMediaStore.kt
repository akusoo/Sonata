package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.provider.MediaStore.Audio.Media
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * Test-only fakes at [MediaLibraryRepository]'s ContentResolver boundary, so JVM tests can run the real
 * repository over real track rows (this project has no Robolectric in its unit-test stack).
 *
 * A row is a map keyed by MediaStore column name; [cursor] serves rows in order. The fake carries every
 * column the repository can ask for (both DATA and RELATIVE_PATH), so it works whatever SDK level the
 * repository reads at. [mockUriParse] and [mockContentUris] stub the Android statics the mapping calls,
 * which throw "not mocked" on the JVM. Call [unmockAll] in an @After.
 */
internal object FakeMediaStore {

    private val COLUMNS: List<String> = listOf(
        Media._ID,
        Media.TITLE,
        Media.ARTIST,
        Media.ARTIST_ID,
        Media.ALBUM,
        Media.ALBUM_ID,
        Media.DURATION,
        Media.TRACK,
        Media.DATE_ADDED,
        Media.YEAR,
        Media.RELATIVE_PATH,
        Media.DATA,
        Media.GENRE,
        Media.DISPLAY_NAME,
    )

    /**
     * One music track row. [folder] is the relative folder key (trailing slash), mirrored into DATA too.
     * [genre] is the raw GENRE column value (API 30+ only; a null here means an untagged track).
     * [fileName] is the DISPLAY_NAME column (i55-a); it defaults to the title with `.mp3`.
     */
    fun row(
        id: Long,
        title: String = "Track $id",
        album: String = "Album",
        albumId: Long = 1L,
        durationMs: Long = 180_000L,
        folder: String = "Music/",
        genre: String? = null,
        fileName: String = "$title.mp3",
    ): Map<String, Any?> = mapOf(
        Media._ID to id,
        Media.TITLE to title,
        Media.ARTIST to "Artist",
        Media.ARTIST_ID to 1L,
        Media.ALBUM to album,
        Media.ALBUM_ID to albumId,
        Media.DURATION to durationMs,
        Media.TRACK to 0,
        Media.DATE_ADDED to 0L,
        Media.YEAR to 0,
        Media.RELATIVE_PATH to folder,
        Media.DATA to "/storage/emulated/0/$folder$title.mp3",
        Media.GENRE to genre,
        Media.DISPLAY_NAME to fileName,
    )

    /** A cursor over [rows]. Each call builds a fresh cursor, so every query starts from the first row. */
    fun cursor(rows: List<Map<String, Any?>>): Cursor {
        var position = -1
        return mockk<Cursor> {
            every { getColumnIndexOrThrow(any()) } answers {
                val name = firstArg<String>()
                COLUMNS.indexOf(name).also { check(it >= 0) { "FakeMediaStore has no column $name" } }
            }
            every { moveToNext() } answers {
                position++
                position < rows.size
            }
            every { getLong(any()) } answers {
                (rows[position][COLUMNS[firstArg<Int>()]] as? Number)?.toLong() ?: 0L
            }
            every { getInt(any()) } answers {
                (rows[position][COLUMNS[firstArg<Int>()]] as? Number)?.toInt() ?: 0
            }
            every { getString(any()) } answers {
                rows[position][COLUMNS[firstArg<Int>()]] as? String
            }
            every { close() } just Runs
        }
    }

    /** A ContentResolver whose every query returns a fresh [cursor] over [rows]. Observer calls are no-ops. */
    fun resolver(rows: List<Map<String, Any?>>): ContentResolver = mockk<ContentResolver> {
        every { query(any(), any(), any(), any(), any()) } answers { cursor(rows) }
        every { registerContentObserver(any(), any(), any()) } just Runs
        every { unregisterContentObserver(any()) } just Runs
    }

    /** The real [MediaLibraryRepository] over [resolver], with [filter] as its library filter. */
    fun libraryOver(
        resolver: ContentResolver,
        filter: Flow<LibraryFilter>,
        scope: CoroutineScope,
        dispatcher: CoroutineDispatcher,
    ): MediaLibraryRepository = MediaLibraryRepository(
        context = mockk<Context> { every { contentResolver } returns resolver },
        ioDispatcher = dispatcher,
        observerHandler = mockk<Handler>(relaxed = true),
        sharingScope = scope,
        libraryFilter = filter,
    )

    fun mockUriParse() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk<Uri>(relaxed = true)
    }

    fun mockContentUris() {
        mockkStatic(ContentUris::class)
        every { ContentUris.withAppendedId(any(), any()) } answers { mockk<Uri>(relaxed = true) }
    }

    fun unmockAll() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }
}
