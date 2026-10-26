package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.flowOf
import org.junit.Test

/**
 * [M3uImporter] (i55-a): preview (decode, parse, match against `allTracks()`, name, existing-playlist check)
 * and save (new playlist or replace), with the repositories mocked at their boundary.
 *
 * The library mock stubs only `allTracks()`. A call to the filtered `tracks()` would throw, which pins the
 * rule that imports match against the unfiltered library.
 */
class M3uImporterTest {

    private val playlistRepository = mockk<PlaylistRepository>()
    private val mediaLibraryRepository = mockk<MediaLibraryRepository>()

    private fun TestScope.newImporter() =
        M3uImporter(playlistRepository, mediaLibraryRepository, StandardTestDispatcher(testScheduler))

    private fun libraryIs(vararg tracks: Track) {
        every { mediaLibraryRepository.allTracks() } returns flowOf(tracks.toList())
    }

    private fun noPlaylistNamed() {
        coEvery { playlistRepository.playlistByName(any()) } returns null
    }

    // ---- preview: name

    @Test
    fun `preview names the playlist after the file without its m3u extension`() = runTest {
        libraryIs()
        noPlaylistNamed()

        val preview = newImporter().preview("#EXTM3U\n".toByteArray(Charsets.UTF_8), "Road Trip.m3u")

        assertThat(preview.name).isEqualTo("Road Trip")
    }

    @Test
    fun `preview strips a m3u8 extension whatever its case`() = runTest {
        libraryIs()
        noPlaylistNamed()

        val preview = newImporter().preview("#EXTM3U\n".toByteArray(Charsets.UTF_8), "Mix.M3U8")

        assertThat(preview.name).isEqualTo("Mix")
    }

    @Test
    fun `preview keeps dots that are not the extension`() = runTest {
        libraryIs()
        noPlaylistNamed()

        val preview = newImporter().preview("#EXTM3U\n".toByteArray(Charsets.UTF_8), "Mix 2.0.m3u")

        assertThat(preview.name).isEqualTo("Mix 2.0")
    }

    // ---- preview: matching

    @Test
    fun `preview matches against allTracks, so a track the library filter hides still matches`() = runTest {
        // 5 s long: the default 30 s minimum-length filter hides it from tracks(), but not from allTracks().
        val hidden = m3uTrack(id = 9L, title = "Short", folder = "Music/", fileName = "short.mp3", durationMs = 5_000L)
        libraryIs(hidden)
        noPlaylistNamed()

        val preview = newImporter().preview("#EXTM3U\nMusic/short.mp3\n".toByteArray(Charsets.UTF_8), "Mix.m3u")

        assertThat(preview.matched).containsExactly(hidden)
        assertThat(preview.notFound).isEmpty()
    }

    @Test
    fun `preview reports matched, not found and duplicate counts from the match`() = runTest {
        val a = m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "a.mp3")
        val b = m3uTrack(id = 2L, title = "b", folder = "Music/", fileName = "b.mp3")
        libraryIs(a, b)
        noPlaylistNamed()

        val preview = newImporter().preview(
            "#EXTM3U\na.mp3\n/old/phone/missing.mp3\nb.mp3\nMusic/a.mp3\n".toByteArray(Charsets.UTF_8),
            "Mix.m3u",
        )

        assertThat(preview.matched).containsExactly(a, b).inOrder()
        assertThat(preview.notFound).containsExactly("/old/phone/missing.mp3")
        assertThat(preview.duplicates).isEqualTo(1)
    }

    @Test
    fun `preview decodes Latin-1 bytes before matching`() = runTest {
        val cafe = m3uTrack(id = 1L, title = "Café", folder = "Music/", fileName = "Café.mp3")
        libraryIs(cafe)
        noPlaylistNamed()
        // Windows-style Latin-1 file: "Music/Caf", then 0xE9, then ".mp3" (not valid UTF-8).
        val latin1Bytes = "#EXTM3U\nMusic/Caf".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(0xE9.toByte()) +
            ".mp3\n".toByteArray(Charsets.ISO_8859_1)

        val preview = newImporter().preview(latin1Bytes, "Old.m3u")

        assertThat(preview.matched).containsExactly(cafe)
    }

    // ---- preview: existing playlist

    @Test
    fun `preview sets existingPlaylistId when a playlist already has that name`() = runTest {
        libraryIs()
        coEvery { playlistRepository.playlistByName("Road Trip") } returns
            PlaylistEntity(id = 7L, name = "Road Trip", createdAt = 0L)

        val preview = newImporter().preview("#EXTM3U\n".toByteArray(Charsets.UTF_8), "Road Trip.m3u")

        assertThat(preview.existingPlaylistId).isEqualTo(7L)
    }

    @Test
    fun `preview leaves existingPlaylistId null when no playlist has that name`() = runTest {
        libraryIs()
        noPlaylistNamed()

        val preview = newImporter().preview("#EXTM3U\n".toByteArray(Charsets.UTF_8), "Road Trip.m3u")

        assertThat(preview.existingPlaylistId).isNull()
    }

    // ---- save

    @Test
    fun `save NEW creates the playlist from the matched tracks in file order and returns its id`() = runTest {
        val t1 = m3uTrack(id = 1L, title = "t1", fileName = "t1.mp3")
        val t3 = m3uTrack(id = 3L, title = "t3", fileName = "t3.mp3")
        // existingPlaylistId is set: NEW still creates a new playlist (that is the "keep both" choice).
        val preview = ImportPreview(
            name = "Road Trip",
            matched = listOf(t3, t1),
            notFound = listOf("/gone.mp3"),
            duplicates = 0,
            existingPlaylistId = 7L,
        )
        coEvery { playlistRepository.importPlaylist("Road Trip", listOf(3L, 1L)) } returns 42L

        val id = newImporter().save(preview, ImportMode.NEW)

        assertThat(id).isEqualTo(42L)
        coVerify(exactly = 1) { playlistRepository.importPlaylist("Road Trip", listOf(3L, 1L)) }
        coVerify(exactly = 0) { playlistRepository.replacePlaylistTracks(any(), any()) }
    }

    @Test
    fun `save REPLACE replaces the existing playlist's tracks and creates no new playlist`() = runTest {
        val t1 = m3uTrack(id = 1L, title = "t1", fileName = "t1.mp3")
        val t3 = m3uTrack(id = 3L, title = "t3", fileName = "t3.mp3")
        val preview = ImportPreview(
            name = "Road Trip",
            matched = listOf(t3, t1),
            notFound = emptyList(),
            duplicates = 0,
            existingPlaylistId = 7L,
        )
        coEvery { playlistRepository.replacePlaylistTracks(7L, listOf(3L, 1L)) } just Runs

        val id = newImporter().save(preview, ImportMode.REPLACE)

        assertThat(id).isEqualTo(7L)
        coVerify(exactly = 1) { playlistRepository.replacePlaylistTracks(7L, listOf(3L, 1L)) }
        coVerify(exactly = 0) { playlistRepository.importPlaylist(any(), any()) }
    }
}
