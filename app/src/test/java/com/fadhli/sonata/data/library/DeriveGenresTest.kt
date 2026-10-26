package com.fadhli.sonata.data.library

import android.content.ContentUris
import android.net.Uri
import com.fadhli.sonata.data.model.NO_GENRE_ID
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
 * [deriveGenres] (grouping, names, counts, sort, the "No genre" entry, representative track) and
 * [tracksOfGenre] (filter and order). Pure functions over [Track] lists, no ContentResolver.
 */
class DeriveGenresTest {

    @Before
    fun setUp() {
        // Uri.EMPTY and the content URIs are Android statics; stub the factory calls so the JVM can build them.
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk<Uri>(relaxed = true)
        mockkStatic(ContentUris::class)
        every { ContentUris.withAppendedId(any(), any()) } answers { fakeUri("content:${secondArg<Long>()}") }
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }

    // ====== deriveGenres: grouping ======

    @Test
    fun `deriveGenres groups case-insensitively and keeps the first spelling met in library order`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "rock", album = "A", albumId = 10),
            fakeTrack(id = 2, genre = "Rock", album = "A", albumId = 10),
            fakeTrack(id = 3, genre = "ROCK", album = "B", albumId = 20),
        )

        val genres = deriveGenres(tracks)

        assertThat(genres).hasSize(1)
        assertThat(genres.single().name).isEqualTo("rock")
        assertThat(genres.single().trackCount).isEqualTo(3)
    }

    @Test
    fun `deriveGenres gives every spelling of a genre one id, distinct from the no-genre id`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Jazz"),
            fakeTrack(id = 2, genre = "jazz"),
            fakeTrack(id = 3, genre = null),
        )

        val genres = deriveGenres(tracks)

        val jazz = genres.first { it.name?.lowercase() == "jazz" }
        assertThat(jazz.id).isNotEqualTo(NO_GENRE_ID)
        assertThat(genres.count { it.name?.lowercase() == "jazz" }).isEqualTo(1)
        // Another track with the same genre resolves to the same id: tracksOfGenre finds both.
        assertThat(tracksOfGenre(tracks, jazz.id).map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    // ====== deriveGenres: counts and duration ======

    @Test
    fun `deriveGenres counts tracks and sums their durations per genre`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock", durationMs = 180_000L),
            fakeTrack(id = 2, genre = "Rock", durationMs = 240_000L),
            fakeTrack(id = 3, genre = "Jazz", durationMs = 300_000L),
        )

        val genres = deriveGenres(tracks)

        val rock = genres.first { it.name == "Rock" }
        assertThat(rock.trackCount).isEqualTo(2)
        assertThat(rock.durationMs).isEqualTo(420_000L)
        val jazz = genres.first { it.name == "Jazz" }
        assertThat(jazz.trackCount).isEqualTo(1)
        assertThat(jazz.durationMs).isEqualTo(300_000L)
    }

    // ====== deriveGenres: order ======

    @Test
    fun `deriveGenres sorts genres by name case-insensitively`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "pop"),
            fakeTrack(id = 2, genre = "Ambient"),
            fakeTrack(id = 3, genre = "jazz"),
        )

        val genres = deriveGenres(tracks)

        assertThat(genres.map { it.name }).containsExactly("Ambient", "jazz", "pop").inOrder()
    }

    @Test
    fun `deriveGenres puts the no-genre entry last even when its tracks come first`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = null),
            fakeTrack(id = 2, genre = "Zeta"),
            fakeTrack(id = 3, genre = "Alpha"),
        )

        val genres = deriveGenres(tracks)

        assertThat(genres.map { it.name }).containsExactly("Alpha", "Zeta", null).inOrder()
        val noGenre = genres.last()
        assertThat(noGenre.id).isEqualTo(NO_GENRE_ID)
        assertThat(noGenre.name).isNull()
        assertThat(noGenre.trackCount).isEqualTo(1)
    }

    @Test
    fun `deriveGenres gives only the no-genre entry when no track has a genre`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = null),
            fakeTrack(id = 2, genre = null),
        )

        val genres = deriveGenres(tracks)

        assertThat(genres).hasSize(1)
        assertThat(genres.single().id).isEqualTo(NO_GENRE_ID)
        assertThat(genres.single().name).isNull()
        assertThat(genres.single().trackCount).isEqualTo(2)
    }

    @Test
    fun `deriveGenres has no no-genre entry when every track has a genre`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock"),
            fakeTrack(id = 2, genre = "Jazz"),
        )

        val genres = deriveGenres(tracks)

        assertThat(genres.map { it.id }).doesNotContain(NO_GENRE_ID)
        assertThat(genres.map { it.name }).containsExactly("Jazz", "Rock").inOrder()
    }

    @Test
    fun `deriveGenres of an empty library is empty, with no no-genre entry`() {
        assertThat(deriveGenres(emptyList())).isEmpty()
    }

    // ====== deriveGenres: representative track ======

    @Test
    fun `deriveGenres takes the representative from the genre's first album by title`() {
        // "Zebra" is the first album the library lists, but "Alpha" is the first by title. Within "Alpha" the
        // lowest track number is id 3. A naive lowest-track-overall pick would choose id 1 (track 1, "Zebra").
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock", album = "Zebra", albumId = 10, trackNumber = 1),
            fakeTrack(id = 2, genre = "Rock", album = "Alpha", albumId = 20, trackNumber = 5),
            fakeTrack(id = 3, genre = "Rock", album = "Alpha", albumId = 20, trackNumber = 2),
        )

        val rock = deriveGenres(tracks).single()

        assertThat(rock.representativeTrackId).isEqualTo(3L)
        assertThat(rock.representativeTrackUri).isEqualTo(tracks[2].contentUri)
    }

    // ====== tracksOfGenre: filter ======

    @Test
    fun `tracksOfGenre returns the tracks of one genre across spellings`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock"),
            fakeTrack(id = 2, genre = "Jazz"),
            fakeTrack(id = 3, genre = "rock"),
        )
        val rockId = deriveGenres(tracks).first { it.name?.lowercase() == "rock" }.id

        val result = tracksOfGenre(tracks, rockId)

        assertThat(result.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test
    fun `tracksOfGenre with NO_GENRE_ID returns only the untagged tracks`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = null),
            fakeTrack(id = 2, genre = "Rock"),
            fakeTrack(id = 3, genre = null),
        )

        val result = tracksOfGenre(tracks, NO_GENRE_ID)

        assertThat(result.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test
    fun `tracksOfGenre returns empty for an unknown id`() {
        val tracks = listOf(fakeTrack(id = 1, genre = "Rock"))

        assertThat(tracksOfGenre(tracks, genreId = 987_654_321L)).isEmpty()
    }

    @Test
    fun `tracksOfGenre of an empty library is empty`() {
        assertThat(tracksOfGenre(emptyList(), NO_GENRE_ID)).isEmpty()
    }

    // ====== tracksOfGenre: order ======

    @Test
    fun `tracksOfGenre sorts by album title case-insensitively, then album id`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock", album = "beta", albumId = 1, trackNumber = 1),
            fakeTrack(id = 2, genre = "Rock", album = "Alpha", albumId = 2, trackNumber = 1),
            // Two albums titled alike: the lower album id comes first.
            fakeTrack(id = 3, genre = "Rock", album = "Same", albumId = 9, trackNumber = 1),
            fakeTrack(id = 4, genre = "Rock", album = "Same", albumId = 3, trackNumber = 1),
        )
        val rockId = deriveGenres(tracks).single().id

        val result = tracksOfGenre(tracks, rockId)

        // Alpha (2), beta (1), then the two "Same" albums: album id 3 (track id 4) before album id 9 (track id 3).
        assertThat(result.map { it.id }).containsExactly(2L, 1L, 4L, 3L).inOrder()
    }

    @Test
    fun `tracksOfGenre orders tracks within an album by track number nulls last, then title, then id`() {
        val tracks = listOf(
            fakeTrack(id = 1, genre = "Rock", album = "A", albumId = 1, title = "Gamma", trackNumber = 2),
            fakeTrack(id = 2, genre = "Rock", album = "A", albumId = 1, title = "Free", trackNumber = null),
            fakeTrack(id = 3, genre = "Rock", album = "A", albumId = 1, title = "Beta", trackNumber = 1),
            fakeTrack(id = 4, genre = "Rock", album = "A", albumId = 1, title = "beta", trackNumber = 1),
            fakeTrack(id = 5, genre = "Rock", album = "A", albumId = 1, title = "Alpha", trackNumber = 1),
        )
        val rockId = deriveGenres(tracks).single().id

        val result = tracksOfGenre(tracks, rockId)

        // Track 1 first, title case-insensitive (Alpha, then Beta/beta tied by id 3 before 4), then track 2,
        // then the untagged track last.
        assertThat(result.map { it.id }).containsExactly(5L, 3L, 4L, 1L, 2L).inOrder()
    }

    // ---- fakes

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }

    private fun fakeTrack(
        id: Long,
        title: String = "Track $id",
        album: String = "Album",
        albumId: Long = 1L,
        durationMs: Long = 180_000L,
        trackNumber: Int? = null,
        genre: String? = null,
    ): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1L,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:$albumId"),
        genre = genre,
    )
}
