package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * [legacyGenreMap] over fake cursors: the API 26-29 path, where genre lives in the MediaStore Genres table
 * (one genre query, then one members query per genre) instead of a column on the track row.
 *
 * The ContentResolver is a mock that answers by URI: the genre list URI returns the genre rows, and each
 * genre's members URI (built by the real `Genres.Members.getContentUri`, stubbed here) returns that genre's
 * AUDIO_ID rows. Plain JVM, no Robolectric.
 */
class LegacyGenreMapTest {

    /** genre `_ID` -> the audio ids in that genre. Set per test. */
    private var membersByGenre: Map<Long, List<Long>> = emptyMap()

    /** genre `_ID` -> name, in the order the genre query returns them. Set per test. */
    private var genreRows: List<Pair<Long, String?>> = emptyList()

    private val resolver = mockk<ContentResolver>()

    @Before
    fun setUp() {
        // Uri.parse backs every MediaStore constant and every URI built here; each call gets its own mock whose
        // toString() is the text it was given, so URIs can be told apart.
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { uriNamed(firstArg()) }
        mockkStatic(MediaStore.Audio.Genres.Members::class)
        every { MediaStore.Audio.Genres.Members.getContentUri(any(), any()) } answers {
            uriNamed("members:${secondArg<Long>()}")
        }
        // Whichever Log call a failing query takes must not throw "not mocked" on the JVM.
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>(), any<Throwable>()) } returns 0
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0
        every { Log.e(any(), any()) } returns 0

        every { resolver.query(any(), any(), any(), any(), any()) } answers { cursorFor(firstArg<Uri?>()) }
        every { resolver.query(any(), any(), any<Bundle>(), any()) } answers { cursorFor(firstArg<Uri?>()) }
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(MediaStore.Audio.Genres.Members::class)
        unmockkStatic(Log::class)
    }

    private fun uriNamed(text: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns text
        return uri
    }

    /** The cursor for [uri]: the genre list, a genre's members, or null for anything else. */
    private fun cursorFor(uri: Uri?): Cursor? {
        // On the plain JVM android.jar stubs, Genres.EXTERNAL_CONTENT_URI is null (getContentUri returns null),
        // so a null URI is the genre list. Member URIs are the non-null mocks built in setUp.
        if (uri == null || uri == MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI) {
            return table(
                columns = listOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                rows = genreRows.map { (id, name) -> listOf(id, name) },
            )
        }
        val genreId = uri.toString().removePrefix("members:").toLongOrNull() ?: return null
        return table(
            columns = listOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
            rows = membersByGenre[genreId].orEmpty().map { listOf(it) },
        )
    }

    /** A cursor over [rows] with [columns] by index. Each call builds a fresh cursor, so every query starts over. */
    private fun table(columns: List<String>, rows: List<List<Any?>>): Cursor {
        var position = -1
        return mockk<Cursor>(relaxed = true) {
            every { getColumnIndex(any()) } answers { columns.indexOf(firstArg<String>()) }
            every { getColumnIndexOrThrow(any()) } answers {
                val name = firstArg<String>()
                columns.indexOf(name).also { check(it >= 0) { "no column $name" } }
            }
            every { moveToNext() } answers {
                position++
                position < rows.size
            }
            every { getLong(any()) } answers { (rows[position][firstArg<Int>()] as Number).toLong() }
            every { getString(any()) } answers { rows[position][firstArg<Int>()] as String? }
            every { isNull(any<Int>()) } answers { rows[position][firstArg<Int>()] == null }
            every { close() } just Runs
        }
    }

    private fun givenGenres(vararg genres: Pair<Long, String?>) {
        genreRows = genres.toList()
    }

    private fun givenMembers(vararg members: Pair<Long, List<Long>>) {
        membersByGenre = members.toMap()
    }

    @Test
    fun `a track in one genre maps to that genre's raw name`() {
        givenGenres(5L to "(17)")
        givenMembers(5L to listOf(100L))

        val map = legacyGenreMap(resolver)

        assertThat(map).containsExactly(100L, "(17)")
    }

    @Test
    fun `a track in two genres takes the genre with the lowest id`() {
        // The genre query lists the higher id first, so a first-seen pick would be wrong.
        givenGenres(9L to "Pop", 3L to "Jazz")
        givenMembers(9L to listOf(100L, 200L), 3L to listOf(100L))

        val map = legacyGenreMap(resolver)

        assertThat(map[100L]).isEqualTo("Jazz")
        assertThat(map[200L]).isEqualTo("Pop")
        assertThat(map).hasSize(2)
    }

    @Test
    fun `a track in no genre is absent from the map`() {
        givenGenres(3L to "Jazz", 4L to "Ambient")
        givenMembers(3L to listOf(100L), 4L to emptyList())

        val map = legacyGenreMap(resolver)

        assertThat(map).containsExactly(100L, "Jazz")
        assertThat(map.containsKey(300L)).isFalse()
    }

    @Test
    fun `an empty genre table gives an empty map`() {
        givenGenres()
        givenMembers()

        assertThat(legacyGenreMap(resolver)).isEmpty()
    }

    @Test
    fun `a throwing genre query gives an empty map instead of an exception`() {
        every { resolver.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI, any(), any(), any(), any()) } throws
            SecurityException("no permission")
        every { resolver.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI, any(), any<Bundle>(), any()) } throws
            SecurityException("no permission")

        val map = legacyGenreMap(resolver)

        assertThat(map).isEmpty()
    }

    @Test
    fun `a null genre cursor gives an empty map`() {
        every { resolver.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI, any(), any(), any(), any()) } returns null
        every { resolver.query(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI, any(), any<Bundle>(), any()) } returns null

        assertThat(legacyGenreMap(resolver)).isEmpty()
    }
}
