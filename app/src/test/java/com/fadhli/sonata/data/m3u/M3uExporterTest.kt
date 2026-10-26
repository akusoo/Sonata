package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [M3uExporter.export] (i55-a): the playlist's resolved tracks as UTF-8 extended M3U bytes, with no byte order
 * mark. The repository is mocked at its boundary.
 */
class M3uExporterTest {

    private val playlistRepository = mockk<PlaylistRepository>()

    @Test
    fun `export writes extended M3U as UTF-8 bytes with no byte order mark`() = runTest {
        val tracks = listOf(
            m3uTrack(
                id = 1L, title = "Sunspot", artist = "Warp", durationMs = 215_000L,
                folder = "Music/", fileName = "Sunspot.mp3", dataPath = "/storage/emulated/0/Music/Sunspot.mp3",
            ),
            m3uTrack(
                id = 2L, title = "光", artist = "宇多田ヒカル", durationMs = 0L,
                folder = "Music/", fileName = "光.mp3",
            ),
        )
        coEvery { playlistRepository.exportTracks(10L) } returns tracks

        val bytes = M3uExporter(playlistRepository, StandardTestDispatcher(testScheduler)).export(10L)

        val expected = "#EXTM3U\n" +
            "#EXTINF:215,Warp - Sunspot\n" +
            "/storage/emulated/0/Music/Sunspot.mp3\n" +
            "#EXTINF:-1,宇多田ヒカル - 光\n" +
            "/storage/emulated/0/Music/光.mp3\n"
        assertThat(String(bytes, Charsets.UTF_8)).isEqualTo(expected)
        // First byte is '#': a byte order mark (EF BB BF) would make it 0xEF.
        assertThat(bytes.first()).isEqualTo('#'.code.toByte())
    }

    @Test
    fun `export of an empty playlist is just the header`() = runTest {
        coEvery { playlistRepository.exportTracks(11L) } returns emptyList()

        val bytes = M3uExporter(playlistRepository, StandardTestDispatcher(testScheduler)).export(11L)

        assertThat(String(bytes, Charsets.UTF_8)).isEqualTo("#EXTM3U\n")
    }
}
