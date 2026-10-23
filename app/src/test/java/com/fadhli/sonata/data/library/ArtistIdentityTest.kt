package com.fadhli.sonata.data.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * Covers the synthetic artist identity that replaces MediaStore's `ARTIST_ID`:
 * [syntheticArtistId] (stable, normalized, distinct per name) and
 * [primaryArtistId] (the "go to artist" target for a collaboration track: the
 * first listed artist).
 *
 * Stability across process deaths cannot be pinned by a unit test without
 * fixing the hash scheme; these tests guard the properties the scheme must keep.
 */
class ArtistIdentityTest {

    // ====== syntheticArtistId ======

    @Test
    fun `same name gives the same id`() {
        assertThat(syntheticArtistId("Daniel Caesar")).isEqualTo(syntheticArtistId("Daniel Caesar"))
    }

    @Test
    fun `names that differ only by case or surrounding whitespace give the same id`() {
        val id = syntheticArtistId("Daniel Caesar")

        assertThat(syntheticArtistId("daniel caesar")).isEqualTo(id)
        assertThat(syntheticArtistId("DANIEL CAESAR")).isEqualTo(id)
        assertThat(syntheticArtistId("  Daniel Caesar  ")).isEqualTo(id)
    }

    @Test
    fun `different names give different ids`() {
        assertThat(syntheticArtistId("Daniel Caesar")).isNotEqualTo(syntheticArtistId("Daniel Caesa"))
        assertThat(syntheticArtistId("Daniel Caesar")).isNotEqualTo(syntheticArtistId("Other"))
        assertThat(syntheticArtistId("Red Velvet")).isNotEqualTo(syntheticArtistId("Redvelvet"))
    }

    @Test
    fun `a realistic set of distinct names yields distinct ids`() {
        val names = (1..300).map { "Artist $it" } + listOf("Daniel Caesar", "Red Velvet", "Simply Red")

        val ids = names.map { syntheticArtistId(it) }.toSet()

        assertThat(ids).hasSize(names.size)
    }

    @Test
    fun `the id does not change between calls in one process`() {
        // Repeated calls agree, so derivation can run any number of times per launch.
        val first = (1..20).map { syntheticArtistId("Stable $it") }
        val second = (1..20).map { syntheticArtistId("Stable $it") }

        assertThat(second).isEqualTo(first)
    }

    // ====== primaryArtistId ======

    @Test
    fun `primary artist is the first artist listed in a collaboration tag`() {
        val track = fakeTrack(artist = "Daniel Caesar & Other")

        assertThat(primaryArtistId(track)).isEqualTo(syntheticArtistId("Daniel Caesar"))
    }

    @Test
    fun `primary artist follows the tag order, not alphabetical order`() {
        val track = fakeTrack(artist = "Other & Daniel Caesar")

        assertThat(primaryArtistId(track)).isEqualTo(syntheticArtistId("Other"))
    }

    @Test
    fun `primary artist of a feat credit is the main artist`() {
        val track = fakeTrack(artist = "Drake (feat. Rihanna)")

        assertThat(primaryArtistId(track)).isEqualTo(syntheticArtistId("Drake"))
    }

    @Test
    fun `primary artist of a track with no artist tag is the unknown artist`() {
        val track = fakeTrack(artist = "")

        assertThat(primaryArtistId(track)).isEqualTo(syntheticArtistId(UNKNOWN_TAG))
    }

    private fun fakeTrack(artist: String): Track = Track(
        id = 1L,
        title = "Track",
        artist = artist,
        artistId = 999L, // a MediaStore id that must not decide identity
        album = "Album",
        albumId = 1L,
        durationMs = 180_000L,
        trackNumber = 1,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )
}
