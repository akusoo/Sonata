package com.fadhli.sonata.data.m3u

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** [m3uExportFileName] (i55-b): the suggested "save as" name for a playlist export. Pure function. */
class M3uFileNamesTest {

    @Test
    fun `a plain name becomes name dot m3u`() {
        assertThat(m3uExportFileName("Road Trip")).isEqualTo("Road Trip.m3u")
    }

    @Test
    fun `each reserved character becomes an underscore`() {
        // The nine characters / \ : * ? " < > |
        assertThat(m3uExportFileName("/\\:*?\"<>|")).isEqualTo("_________.m3u")
    }

    @Test
    fun `reserved characters inside a name are replaced in place`() {
        assertThat(m3uExportFileName("AC/DC: Live?")).isEqualTo("AC_DC_ Live_.m3u")
    }

    @Test
    fun `repeated reserved characters are each replaced`() {
        assertThat(m3uExportFileName("a//b")).isEqualTo("a__b.m3u")
    }

    @Test
    fun `other characters, including non-ASCII, are kept`() {
        assertThat(m3uExportFileName("Lagu Ñ & 日本 (live) #1 - mix")).isEqualTo("Lagu Ñ & 日本 (live) #1 - mix.m3u")
    }

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertThat(m3uExportFileName("  Mix  ")).isEqualTo("Mix.m3u")
    }

    @Test
    fun `a blank name falls back to Playlist`() {
        assertThat(m3uExportFileName("")).isEqualTo("Playlist.m3u")
        assertThat(m3uExportFileName("   ")).isEqualTo("Playlist.m3u")
    }
}
