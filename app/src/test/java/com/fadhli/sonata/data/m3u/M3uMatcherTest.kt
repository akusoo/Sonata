package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [M3uMatcher.match] (i55-a). Matching is by path suffix (longest run of trailing segments after normalizing
 * case, slashes, `.`/`..`, and the storage-volume prefix), then by EXTINF artist and title when the file-name
 * candidates tie or none exist. These tests use made-up paths: they do not show that another app's real
 * paths match on a phone (that is checked on the device).
 */
class M3uMatcherTest {

    @Test
    fun `matches an absolute path from another phone's SD card volume`() {
        val library = listOf(m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "a.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("/storage/1A2B-3C4D/Music/a.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
        assertThat(result.notFound).isEmpty()
    }

    @Test
    fun `matches an absolute path with an unknown root by its trailing folder and file name`() {
        val library = listOf(m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "a.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("/sdcard/Music/a.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
    }

    @Test
    fun `matches a relative path by its trailing folder and file name`() {
        val library = listOf(m3uTrack(id = 1L, title = "song", folder = "Music/Album/", fileName = "song.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("Album/song.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
    }

    @Test
    fun `normalizes dot and dot-dot segments in relative paths`() {
        val library = listOf(
            m3uTrack(id = 1L, title = "song", folder = "Music/", fileName = "song.mp3"),
            m3uTrack(id = 2L, title = "other", folder = "Music/Album/", fileName = "other.mp3"),
        )

        val result = M3uMatcher.match(
            listOf(m3uEntry("./Album/other.mp3"), m3uEntry("../Music/song.mp3")),
            library,
        )

        assertThat(result.matched).containsExactly(library[1], library[0]).inOrder()
        assertThat(result.duplicates).isEqualTo(0)
    }

    @Test
    fun `matches a bare file name when only one track carries it`() {
        val library = listOf(m3uTrack(id = 1L, title = "song", folder = "Music/Album/", fileName = "song.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("song.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
    }

    @Test
    fun `ignores case in the volume name, folders and file name`() {
        val library = listOf(m3uTrack(id = 1L, title = "Song", folder = "Music/Album/", fileName = "Song.MP3"))

        val result = M3uMatcher.match(listOf(m3uEntry("/STORAGE/EMULATED/0/music/ALBUM/song.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
    }

    @Test
    fun `the same file name in two folders is resolved by the longer folder suffix`() {
        val rock = m3uTrack(id = 1L, title = "Song", folder = "Music/Rock/", fileName = "song.mp3")
        val jazz = m3uTrack(id = 2L, title = "Song", folder = "Music/Jazz/", fileName = "song.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("/storage/emulated/0/Music/Jazz/song.mp3"), m3uEntry("Rock/song.mp3")),
            listOf(rock, jazz),
        )

        assertThat(result.matched).containsExactly(jazz, rock).inOrder()
        assertThat(result.notFound).isEmpty()
    }

    @Test
    fun `a true tie on the file name is resolved by the EXTINF artist and title`() {
        val a = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "A/", fileName = "song.mp3")
        val b = m3uTrack(id = 2L, title = "Other Song", artist = "Someone", folder = "B/", fileName = "song.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("song.mp3", extArtist = "Warp", extTitle = "Sunspot")),
            listOf(a, b),
        )

        assertThat(result.matched).containsExactly(a)
        assertThat(result.notFound).isEmpty()
    }

    @Test
    fun `EXTINF artist and title compare case-insensitively and trimmed`() {
        val a = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "A/", fileName = "song.mp3")
        val b = m3uTrack(id = 2L, title = "Other Song", artist = "Someone", folder = "B/", fileName = "song.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("song.mp3", extArtist = "  warp ", extTitle = "SUNSPOT ")),
            listOf(a, b),
        )

        assertThat(result.matched).containsExactly(a)
    }

    @Test
    fun `a true tie with no EXTINF is not found`() {
        val a = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "A/", fileName = "song.mp3")
        val b = m3uTrack(id = 2L, title = "Other Song", artist = "Someone", folder = "B/", fileName = "song.mp3")

        val result = M3uMatcher.match(listOf(m3uEntry("song.mp3")), listOf(a, b))

        assertThat(result.matched).isEmpty()
        assertThat(result.notFound).containsExactly("song.mp3")
    }

    @Test
    fun `a tie where the EXTINF artist and title fit both candidates is not found`() {
        val a = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "A/", fileName = "song.mp3")
        val b = m3uTrack(id = 2L, title = "Sunspot", artist = "Warp", folder = "B/", fileName = "song.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("song.mp3", extArtist = "Warp", extTitle = "Sunspot")),
            listOf(a, b),
        )

        assertThat(result.matched).isEmpty()
        assertThat(result.notFound).containsExactly("song.mp3")
    }

    @Test
    fun `when no track matches by file name, EXTINF matches exactly one library track`() {
        val sunspot = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "Music/", fileName = "sunspot_v2.mp3")
        val other = m3uTrack(id = 2L, title = "Other Song", artist = "Someone", folder = "Music/", fileName = "other.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("/old/phone/Lost.mp3", extArtist = "Warp", extTitle = "Sunspot")),
            listOf(sunspot, other),
        )

        assertThat(result.matched).containsExactly(sunspot)
        assertThat(result.notFound).isEmpty()
    }

    @Test
    fun `when no track matches by file name, EXTINF fitting two library tracks is not found`() {
        val a = m3uTrack(id = 1L, title = "Sunspot", artist = "Warp", folder = "A/", fileName = "one.mp3")
        val b = m3uTrack(id = 2L, title = "Sunspot", artist = "Warp", folder = "B/", fileName = "two.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("/old/phone/Lost.mp3", extArtist = "Warp", extTitle = "Sunspot")),
            listOf(a, b),
        )

        assertThat(result.matched).isEmpty()
        assertThat(result.notFound).containsExactly("/old/phone/Lost.mp3")
    }

    @Test
    fun `duplicate entries are dropped, the first occurrence kept, and counted`() {
        val a = m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "song.mp3")
        val b = m3uTrack(id = 2L, title = "b", folder = "Music/", fileName = "other.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("song.mp3"), m3uEntry("other.mp3"), m3uEntry("song.mp3")),
            listOf(a, b),
        )

        assertThat(result.matched).containsExactly(a, b).inOrder()
        assertThat(result.duplicates).isEqualTo(1)
    }

    @Test
    fun `two different lines that resolve to the same track count as one duplicate`() {
        val a = m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "a.mp3")

        val result = M3uMatcher.match(
            listOf(m3uEntry("/storage/emulated/0/Music/a.mp3"), m3uEntry("a.mp3")),
            listOf(a),
        )

        assertThat(result.matched).containsExactly(a)
        assertThat(result.duplicates).isEqualTo(1)
    }

    @Test
    fun `an http or https line never matches a local file of the same name`() {
        val library = listOf(m3uTrack(id = 1L, title = "song", folder = "Music/", fileName = "song.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("https://radio.example/Music/song.mp3")), library)

        assertThat(result.matched).isEmpty()
        assertThat(result.notFound).containsExactly("https://radio.example/Music/song.mp3")
    }

    @Test
    fun `a track in the storage root matches an absolute path at the storage root`() {
        val library = listOf(m3uTrack(id = 1L, title = "a", folder = "", fileName = "a.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("/storage/emulated/0/a.mp3")), library)

        assertThat(result.matched).containsExactly(library[0])
    }

    @Test
    fun `a path that matches nothing is returned as written in notFound`() {
        val library = listOf(m3uTrack(id = 1L, title = "a", folder = "Music/", fileName = "a.mp3"))

        val result = M3uMatcher.match(listOf(m3uEntry("/old/phone/Lost Song.mp3")), library)

        assertThat(result.matched).isEmpty()
        assertThat(result.notFound).containsExactly("/old/phone/Lost Song.mp3")
        assertThat(result.duplicates).isEqualTo(0)
    }

    @Test
    fun `an empty library matches nothing, and an empty playlist matches nothing`() {
        val nothingMatched = M3uMatcher.match(listOf(m3uEntry("a.mp3")), emptyList<Track>())
        assertThat(nothingMatched.matched).isEmpty()
        assertThat(nothingMatched.notFound).containsExactly("a.mp3")

        val nothingToMatch = M3uMatcher.match(emptyList(), listOf(m3uTrack(id = 1L, fileName = "a.mp3")))
        assertThat(nothingToMatch.matched).isEmpty()
        assertThat(nothingToMatch.notFound).isEmpty()
        assertThat(nothingToMatch.duplicates).isEqualTo(0)
    }
}
