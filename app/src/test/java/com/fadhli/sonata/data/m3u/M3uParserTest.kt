package com.fadhli.sonata.data.m3u

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [M3uParser.parse] (i55-a), one test per bullet of the handoff's parser list.
 *
 * Choices pinned here, flagged in the i55-a status file: the parser keeps relative `.`/`..` segments as
 * written (the matcher normalizes them), keeps an http(s) line as an entry holding its URL (the matcher counts
 * it not found and never matches it), and applies an `#EXTINF` only to the path line right after it.
 */
class M3uParserTest {

    @Test
    fun `strips a UTF-8 byte order mark so it does not stick to the first path`() {
        val entries = M3uParser.parse("\uFEFF#EXTM3U\n/storage/emulated/0/Music/a.mp3\n")

        assertThat(entries.map { it.path }).containsExactly("/storage/emulated/0/Music/a.mp3")
    }

    @Test
    fun `strips the byte order mark when the file has no header`() {
        val entries = M3uParser.parse("\uFEFFa.mp3\nb.mp3\n")

        assertThat(entries.map { it.path }).containsExactly("a.mp3", "b.mp3").inOrder()
    }

    @Test
    fun `handles CRLF line endings with no carriage return left in any path`() {
        val entries = M3uParser.parse("#EXTM3U\r\n#EXTINF:120,Warp - Sunspot\r\na.mp3\r\nb.mp3\r\n")

        assertThat(entries.map { it.path }).containsExactly("a.mp3", "b.mp3").inOrder()
        assertThat(entries.first().extTitle).isEqualTo("Sunspot")
    }

    @Test
    fun `handles bare CR line endings`() {
        val entries = M3uParser.parse("#EXTM3U\ra.mp3\rb.mp3\r")

        assertThat(entries.map { it.path }).containsExactly("a.mp3", "b.mp3").inOrder()
    }

    @Test
    fun `reads a plain M3U with no EXTM3U header`() {
        val entries = M3uParser.parse("/storage/emulated/0/Music/a.mp3\n/storage/emulated/0/Music/b.mp3\n")

        assertThat(entries.map { it.path })
            .containsExactly("/storage/emulated/0/Music/a.mp3", "/storage/emulated/0/Music/b.mp3").inOrder()
        assertThat(entries.all { it.extTitle == null && it.extArtist == null && it.durationSeconds == null }).isTrue()
    }

    @Test
    fun `skips blank lines`() {
        val entries = M3uParser.parse("#EXTM3U\n\na.mp3\n\n\nb.mp3\n\n")

        assertThat(entries.map { it.path }).containsExactly("a.mp3", "b.mp3").inOrder()
    }

    @Test
    fun `ignores comment lines other than EXTINF`() {
        val entries = M3uParser.parse("#EXTM3U\n#PLAYLIST:Road Trip\n# made by hand\na.mp3\n")

        assertThat(entries.map { it.path }).containsExactly("a.mp3")
        assertThat(entries.single().extTitle).isNull()
    }

    @Test
    fun `reads artist, title and duration from EXTINF split on the first dash`() {
        val entry = M3uParser.parse("#EXTM3U\n#EXTINF:215,Warp - Sunspot\na.mp3\n").single()

        assertThat(entry.extArtist).isEqualTo("Warp")
        assertThat(entry.extTitle).isEqualTo("Sunspot")
        assertThat(entry.durationSeconds).isEqualTo(215)
    }

    @Test
    fun `keeps everything after the first dash in the title`() {
        val entry = M3uParser.parse("#EXTM3U\n#EXTINF:200,Artist - Song - Remix\na.mp3\n").single()

        assertThat(entry.extArtist).isEqualTo("Artist")
        assertThat(entry.extTitle).isEqualTo("Song - Remix")
    }

    @Test
    fun `reads a title-only EXTINF with no artist, and a -1 duration as unknown`() {
        val entry = M3uParser.parse("#EXTM3U\n#EXTINF:-1,Sunspot\na.mp3\n").single()

        assertThat(entry.extArtist).isNull()
        assertThat(entry.extTitle).isEqualTo("Sunspot")
        assertThat(entry.durationSeconds).isNull()
    }

    @Test
    fun `applies an EXTINF only to the path line right after it`() {
        val entries = M3uParser.parse("#EXTM3U\n#EXTINF:1,Warp - Sunspot\na.mp3\nb.mp3\n")

        assertThat(entries[0].extTitle).isEqualTo("Sunspot")
        assertThat(entries[1].extTitle).isNull()
        assertThat(entries[1].extArtist).isNull()
        assertThat(entries[1].durationSeconds).isNull()
    }

    @Test
    fun `decodes file URIs and percent-escaped spaces`() {
        val entries = M3uParser.parse("file:///storage/emulated/0/Music/My%20Song.mp3\n")

        assertThat(entries.single().path).isEqualTo("/storage/emulated/0/Music/My Song.mp3")
    }

    @Test
    fun `decodes percent-escaped UTF-8 multi-byte characters in file URIs`() {
        // %E6%9B%B2 is the UTF-8 bytes of U+66F2; %C3%A9 is e-acute (U+00E9).
        val entries = M3uParser.parse("file:///storage/emulated/0/Music/%E6%9B%B2.mp3\nfile:///Music/Caf%C3%A9.mp3\n")

        assertThat(entries.map { it.path })
            .containsExactly("/storage/emulated/0/Music/\u66F2.mp3", "/Music/Caf\u00E9.mp3").inOrder()
    }

    @Test
    fun `turns backslashes into forward slashes`() {
        val entry = M3uParser.parse("Music\\Album\\song.mp3\n").single()

        assertThat(entry.path).isEqualTo("Music/Album/song.mp3")
    }

    @Test
    fun `keeps a Windows drive letter as an ordinary first segment`() {
        val entry = M3uParser.parse("C:\\Music\\a.mp3\n").single()

        assertThat(entry.path).isEqualTo("C:/Music/a.mp3")
    }

    @Test
    fun `keeps relative paths as written, including dot and dot-dot segments`() {
        val entries = M3uParser.parse("song.mp3\nAlbum/song.mp3\n./song.mp3\n../Music/song.mp3\n")

        assertThat(entries.map { it.path })
            .containsExactly("song.mp3", "Album/song.mp3", "./song.mp3", "../Music/song.mp3").inOrder()
    }

    @Test
    fun `keeps an http or https line as an entry holding its URL, never as a local path`() {
        val entries = M3uParser.parse(
            "#EXTM3U\n#EXTINF:-1,Radio\nhttp://radio.example/live.mp3\nhttps://radio.example/Music/b.mp3\na.mp3\n",
        )

        assertThat(entries.map { it.path })
            .containsExactly("http://radio.example/live.mp3", "https://radio.example/Music/b.mp3", "a.mp3").inOrder()
        assertThat(entries[0].extTitle).isEqualTo("Radio")
    }

    @Test
    fun `reads Indonesian and Japanese text without damage`() {
        val entries = M3uParser.parse(
            "#EXTM3U\n" +
                "#EXTINF:240,Ratna Antika - Lagu Rindu\n" +
                "/storage/emulated/0/Musik/Lagu Rindu.mp3\n" +
                "#EXTINF:200,宇多田ヒカル - 光\n" +
                "/storage/emulated/0/Music/光.mp3\n",
        )

        assertThat(entries[0].extArtist).isEqualTo("Ratna Antika")
        assertThat(entries[0].extTitle).isEqualTo("Lagu Rindu")
        assertThat(entries[0].path).isEqualTo("/storage/emulated/0/Musik/Lagu Rindu.mp3")
        assertThat(entries[1].extArtist).isEqualTo("宇多田ヒカル")
        assertThat(entries[1].extTitle).isEqualTo("光")
        assertThat(entries[1].path).isEqualTo("/storage/emulated/0/Music/光.mp3")
    }

    @Test
    fun `empty text and a header-only file both give no entries`() {
        assertThat(M3uParser.parse("")).isEmpty()
        assertThat(M3uParser.parse("#EXTM3U\n")).isEmpty()
    }
}
