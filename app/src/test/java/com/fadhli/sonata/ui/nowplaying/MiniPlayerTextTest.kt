package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Unit tests for mini-player text line formatting.
 *
 * Covers the logic that determines how to display the title and artist:
 * title alone when artist is empty/blank, or both lines when artist is present.
 */
class MiniPlayerTextTest {

    // ===== Empty artist cases =====

    @Test
    fun `empty artist returns only title`() {
        val result = miniPlayerTextLines(title = "Song Title", artist = "")
        assertThat(result).isEqualTo(listOf("Song Title"))
    }

    @Test
    fun `blank artist with spaces returns only title`() {
        val result = miniPlayerTextLines(title = "Song Title", artist = "   ")
        assertThat(result).isEqualTo(listOf("Song Title"))
    }

    @Test
    fun `blank artist with tabs and newlines returns only title`() {
        val result = miniPlayerTextLines(title = "Another Song", artist = "\t\n  ")
        assertThat(result).isEqualTo(listOf("Another Song"))
    }

    // ===== Both present cases =====

    @Test
    fun `with artist present returns title then artist`() {
        val result = miniPlayerTextLines(title = "Song Title", artist = "Artist Name")
        assertThat(result).isEqualTo(listOf("Song Title", "Artist Name"))
    }

    @Test
    fun `title and artist maintain their exact order`() {
        val result = miniPlayerTextLines(title = "First", artist = "Second")
        assertThat(result.size).isEqualTo(2)
        assertThat(result[0]).isEqualTo("First")
        assertThat(result[1]).isEqualTo("Second")
    }

    @Test
    fun `artist with single space is not blank`() {
        val result = miniPlayerTextLines(title = "Track", artist = " ")
        assertThat(result).isEqualTo(listOf("Track", " "))
    }

    // ===== Title characteristics =====

    @Test
    fun `title with special characters is passed through unchanged`() {
        val title = "Song (Remix) - Special & 中文"
        val result = miniPlayerTextLines(title = title, artist = "")
        assertThat(result).isEqualTo(listOf(title))
    }

    @Test
    fun `title with numbers and symbols preserved`() {
        val title = "123 @#$% Track!!!"
        val result = miniPlayerTextLines(title = title, artist = "Artist")
        assertThat(result[0]).isEqualTo(title)
    }

    // ===== Artist trimming behavior =====

    @Test
    fun `artist is not trimmed when present and non-blank`() {
        val artist = "  Leading and Trailing  "
        val result = miniPlayerTextLines(title = "Title", artist = artist)
        assertThat(result[1]).isEqualTo(artist)
    }

    @Test
    fun `artist with internal spaces is preserved`() {
        val artist = "Artist   With   Spaces"
        val result = miniPlayerTextLines(title = "Title", artist = artist)
        assertThat(result[1]).isEqualTo(artist)
    }

    @Test
    fun `artist leading and trailing whitespace is not removed`() {
        val artist = " Artist "
        val result = miniPlayerTextLines(title = "Title", artist = artist)
        assertThat(result[1]).isEqualTo(" Artist ")
    }

    // ===== Edge cases with empty title =====

    @Test
    fun `empty title with empty artist returns only empty title`() {
        val result = miniPlayerTextLines(title = "", artist = "")
        assertThat(result).isEqualTo(listOf(""))
    }

    @Test
    fun `empty title with non-empty artist returns both`() {
        val result = miniPlayerTextLines(title = "", artist = "Artist")
        assertThat(result).isEqualTo(listOf("", "Artist"))
    }

    // ===== List structure =====

    @Test
    fun `result is always a list`() {
        val result1 = miniPlayerTextLines(title = "Title", artist = "")
        val result2 = miniPlayerTextLines(title = "Title", artist = "Artist")
        assertThat(result1).isInstanceOf(List::class.java)
        assertThat(result2).isInstanceOf(List::class.java)
    }

    @Test
    fun `single-line result has exactly one element`() {
        val result = miniPlayerTextLines(title = "Title", artist = "")
        assertThat(result.size).isEqualTo(1)
    }

    @Test
    fun `two-line result has exactly two elements`() {
        val result = miniPlayerTextLines(title = "Title", artist = "Artist")
        assertThat(result.size).isEqualTo(2)
    }

    // ===== Consistency with blank check =====

    @Test
    fun `artist blank check uses isBlank semantics`() {
        // All of these should be treated as blank
        val blankArtists = listOf("", "   ", "\t", "\n", " \t\n ")
        for (artist in blankArtists) {
            val result = miniPlayerTextLines(title = "Title", artist = artist)
            assertThat(result.size).isEqualTo(1)
        }
    }
}
