package com.fadhli.sonata.data.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** [normalizeGenre]: raw MediaStore genre tag -> display name, or null for "no genre". Pure JVM. */
class NormalizeGenreTest {

    // ---- ID3v1 numeric codes

    @Test
    fun `parenthesised ID3v1 code maps to its name`() {
        assertThat(normalizeGenre("(17)")).isEqualTo("Rock")
    }

    @Test
    fun `bare ID3v1 number maps to its name`() {
        assertThat(normalizeGenre("17")).isEqualTo("Rock")
    }

    @Test
    fun `ID3v1 table covers the original 0 to 79 range`() {
        assertThat(normalizeGenre("(0)")).isEqualTo("Blues")
        assertThat(normalizeGenre("(7)")).isEqualTo("Hip-Hop")
        assertThat(normalizeGenre("(8)")).isEqualTo("Jazz")
        assertThat(normalizeGenre("(12)")).isEqualTo("Other")
        assertThat(normalizeGenre("(13)")).isEqualTo("Pop")
    }

    @Test
    fun `ID3v1 table extends to the Winamp code 191`() {
        // Winamp extension codes are named, so 191 is no longer the raw number.
        assertThat(normalizeGenre("(191)")).isNotNull()
        assertThat(normalizeGenre("(191)")).isNotEqualTo("(191)")
    }

    @Test
    fun `text after a code wins over the code name`() {
        assertThat(normalizeGenre("(17)Rock")).isEqualTo("Rock")
        assertThat(normalizeGenre("(4)Eurodance")).isEqualTo("Eurodance")
    }

    @Test
    fun `a code with no text gives the table name, not the text-less number`() {
        assertThat(normalizeGenre("(4)")).isEqualTo("Disco")
    }

    @Test
    fun `out-of-range numbers are kept as the trimmed raw text`() {
        assertThat(normalizeGenre("(192)")).isEqualTo("(192)")
        assertThat(normalizeGenre("(999)")).isEqualTo("(999)")
        assertThat(normalizeGenre("999")).isEqualTo("999")
    }

    // ---- Winamp refinements

    @Test
    fun `RX refinement becomes Remix`() {
        assertThat(normalizeGenre("(RX)")).isEqualTo("Remix")
    }

    @Test
    fun `CR refinement becomes Cover`() {
        assertThat(normalizeGenre("(CR)")).isEqualTo("Cover")
    }

    // ---- trimming and blanks

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertThat(normalizeGenre(" Jazz ")).isEqualTo("Jazz")
        assertThat(normalizeGenre("  (17)  ")).isEqualTo("Rock")
    }

    @Test
    fun `null, empty and blank input is no genre`() {
        assertThat(normalizeGenre(null)).isNull()
        assertThat(normalizeGenre("")).isNull()
        assertThat(normalizeGenre("   ")).isNull()
    }

    // ---- placeholders

    @Test
    fun `Unknown is no genre`() {
        assertThat(normalizeGenre("Unknown")).isNull()
        assertThat(normalizeGenre(" Unknown ")).isNull()
    }

    @Test
    fun `unknown placeholders are no genre case-insensitively`() {
        assertThat(normalizeGenre("unknown")).isNull()
        assertThat(normalizeGenre("UNKNOWN")).isNull()
        assertThat(normalizeGenre("<unknown>")).isNull()
        assertThat(normalizeGenre("<UNKNOWN>")).isNull()
    }

    // ---- plain names

    @Test
    fun `plain names pass through untouched`() {
        assertThat(normalizeGenre("Ambient")).isEqualTo("Ambient")
        assertThat(normalizeGenre("Hip-Hop")).isEqualTo("Hip-Hop")
        assertThat(normalizeGenre("Post-Rock")).isEqualTo("Post-Rock")
        assertThat(normalizeGenre("R&B")).isEqualTo("R&B")
        assertThat(normalizeGenre("Drum & Bass")).isEqualTo("Drum & Bass")
    }

    @Test
    fun `letter case of a plain name is kept`() {
        // Grouping is case-insensitive in deriveGenres; normalization itself never changes case.
        assertThat(normalizeGenre("ambient")).isEqualTo("ambient")
    }

    @Test
    fun `multi-genre strings are not split`() {
        assertThat(normalizeGenre("Rock; Pop")).isEqualTo("Rock; Pop")
    }
}
