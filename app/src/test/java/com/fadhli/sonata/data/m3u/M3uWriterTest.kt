package com.fadhli.sonata.data.m3u

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [M3uWriter.write] (i55-a): extended M3U text, `\n` endings, `#EXTINF` seconds rounded down and `-1` when the
 * length is unknown, the absolute export path (DATA when present, else derived). The round-trip tests run the
 * writer's output back through the decoder, parser and matcher.
 */
class M3uWriterTest {

    @Test
    fun `writes the exact extended M3U text for one track, with seconds rounded down`() {
        val track = m3uTrack(
            id = 1L, title = "Sunspot", artist = "Warp", durationMs = 215_999L,
            folder = "Music/", fileName = "Sunspot.mp3", dataPath = "/storage/emulated/0/Music/Sunspot.mp3",
        )

        assertThat(M3uWriter.write(listOf(track)))
            .isEqualTo("#EXTM3U\n#EXTINF:215,Warp - Sunspot\n/storage/emulated/0/Music/Sunspot.mp3\n")
    }

    @Test
    fun `writes -1 as the duration of a track whose length is unknown`() {
        val track = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", durationMs = 0L, fileName = "Sunspot.mp3")

        assertThat(M3uWriter.write(listOf(track))).contains("#EXTINF:-1,Warp - Sunspot\n")
    }

    @Test
    fun `writes the derived storage path when the track has no DATA path`() {
        val track = m3uTrack(id = 1L, title = "a", folder = "Music/Rec/", fileName = "a.mp3", dataPath = "")

        assertThat(M3uWriter.write(listOf(track))).contains("\n/storage/emulated/0/Music/Rec/a.mp3\n")
    }

    @Test
    fun `writes the DATA path, not the derived one, when DATA is present`() {
        val track = m3uTrack(
            id = 1L, title = "a", folder = "Music/Rec/", fileName = "a.mp3",
            dataPath = "/storage/1A2B-3C4D/Music/Rec/a.mp3",
        )

        assertThat(M3uWriter.write(listOf(track))).contains("\n/storage/1A2B-3C4D/Music/Rec/a.mp3\n")
    }

    @Test
    fun `writes the tracks in the order given`() {
        val tracks = listOf(
            m3uTrack(id = 3L, title = "c", fileName = "c.mp3"),
            m3uTrack(id = 1L, title = "a", fileName = "a.mp3"),
            m3uTrack(id = 2L, title = "b", fileName = "b.mp3"),
        )

        val pathLines = M3uWriter.write(tracks).lines().filter { it.startsWith("/") }

        assertThat(pathLines).containsExactly(
            "/storage/emulated/0/Music/c.mp3",
            "/storage/emulated/0/Music/a.mp3",
            "/storage/emulated/0/Music/b.mp3",
        ).inOrder()
    }

    @Test
    fun `writes an empty playlist as just the header`() {
        assertThat(M3uWriter.write(emptyList())).isEqualTo("#EXTM3U\n")
    }

    @Test
    fun `writes a non-ASCII artist, title and file name as they are`() {
        val track = m3uTrack(
            id = 1L, title = "光", artist = "宇多田ヒカル",
            folder = "Music/", fileName = "光.mp3",
        )

        assertThat(M3uWriter.write(listOf(track)))
            .isEqualTo("#EXTM3U\n#EXTINF:180,宇多田ヒカル - 光\n/storage/emulated/0/Music/光.mp3\n")
    }

    @Test
    fun `a title containing a dash survives writer then parser`() {
        val text = M3uWriter.write(listOf(m3uTrack(id = 1L, title = "Sunspot - Remix", artist = "Warp", fileName = "s.mp3")))

        val entry = M3uParser.parse(text).single()

        assertThat(entry.extArtist).isEqualTo("Warp")
        assertThat(entry.extTitle).isEqualTo("Sunspot - Remix")
    }

    // ---- round trip: writer -> (bytes) -> parser -> matcher gives back the same tracks in the same order

    private val roundTripLibrary = listOf(
        // Same file name in two folders: the matcher must resolve each by its folder.
        m3uTrack(id = 1L, title = "Song", folder = "Music/Rock/", fileName = "song.mp3", dataPath = "/storage/emulated/0/Music/Rock/song.mp3"),
        m3uTrack(id = 2L, title = "Song", folder = "Music/Jazz/", fileName = "song.mp3"),
        // A space in the folder and file name, and a title with a dash.
        m3uTrack(id = 3L, title = "Sunspot - Remix", artist = "Warp", folder = "Music/My Mix/", fileName = "Sunspot Remix.mp3"),
        // Non-ASCII file name, and an unknown duration (-1 on the way out).
        m3uTrack(id = 4L, title = "光", artist = "宇多田", folder = "Music/", fileName = "光.mp3", durationMs = 0L),
    )

    @Test
    fun `writer, parser and matcher give back the same tracks in the same order`() {
        val playlist = listOf(roundTripLibrary[3], roundTripLibrary[1], roundTripLibrary[0], roundTripLibrary[2])

        val result = M3uMatcher.match(M3uParser.parse(M3uWriter.write(playlist)), roundTripLibrary)

        assertThat(result.matched).containsExactlyElementsIn(playlist).inOrder()
        assertThat(result.notFound).isEmpty()
        assertThat(result.duplicates).isEqualTo(0)
    }

    @Test
    fun `the round trip also survives the byte step, UTF-8 encode then decode`() {
        val playlist = listOf(roundTripLibrary[2], roundTripLibrary[3], roundTripLibrary[1])
        val bytes = M3uWriter.write(playlist).toByteArray(Charsets.UTF_8)

        val result = M3uMatcher.match(M3uParser.parse(decodeM3uBytes(bytes)), roundTripLibrary)

        assertThat(result.matched).containsExactlyElementsIn(playlist).inOrder()
        assertThat(result.notFound).isEmpty()
    }
}
