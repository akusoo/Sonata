package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** [onlineAlbumKey] (i116-a): one key per album, from its title and primary artist, never the MediaStore id. */
class OnlineAlbumKeyTest {

    @Test
    fun `the same album with different case, padding and spacing has one key`() {
        val key = onlineAlbumKey("Abbey Road", "The Beatles")

        assertThat(key).isNotNull()
        assertThat(onlineAlbumKey("  abbey   ROAD ", " the beatles  ")).isEqualTo(key)
    }

    @Test
    fun `punctuation is kept, so an edition suffix gives a different key`() {
        // The key identifies the album as the library names it. Folding for matching happens later, in the matcher.
        assertThat(onlineAlbumKey("Abbey Road (Remastered)", "The Beatles"))
            .isNotEqualTo(onlineAlbumKey("Abbey Road", "The Beatles"))
    }

    @Test
    fun `the same title by different artists has different keys`() {
        assertThat(onlineAlbumKey("Greatest Hits", "Queen"))
            .isNotEqualTo(onlineAlbumKey("Greatest Hits", "ABBA"))
    }

    @Test
    fun `words moved between title and artist do not collide`() {
        assertThat(onlineAlbumKey("a b", "c")).isNotEqualTo(onlineAlbumKey("a", "b c"))
    }

    @Test
    fun `a pipe in the title does not collide with a split on the artist`() {
        assertThat(onlineAlbumKey("a|b", "c")).isNotEqualTo(onlineAlbumKey("a", "b|c"))
    }

    @Test
    fun `an album with no title is never queried`() {
        assertThat(onlineAlbumKey(null, "The Beatles")).isNull()
        assertThat(onlineAlbumKey("", "The Beatles")).isNull()
        assertThat(onlineAlbumKey("   ", "The Beatles")).isNull()
    }

    @Test
    fun `the unknown title placeholders are never queried, in any case`() {
        assertThat(onlineAlbumKey("Unknown", "The Beatles")).isNull()
        assertThat(onlineAlbumKey("unknown", "The Beatles")).isNull()
        assertThat(onlineAlbumKey("<unknown>", "The Beatles")).isNull()
        assertThat(onlineAlbumKey("  <UNKNOWN> ", "The Beatles")).isNull()
    }

    @Test
    fun `an album with no artist, a blank artist or an unknown artist is never queried`() {
        assertThat(onlineAlbumKey("Abbey Road", null)).isNull()
        assertThat(onlineAlbumKey("Abbey Road", "")).isNull()
        assertThat(onlineAlbumKey("Abbey Road", "<unknown>")).isNull()
    }
}
