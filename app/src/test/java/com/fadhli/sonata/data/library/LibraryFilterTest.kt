package com.fadhli.sonata.data.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * Pure-logic tests for the library filter (i50-a): the folder keys derived from MediaStore paths
 * ([folderFromDataPath] for API 26-28's DATA column, [folderFromRelativePath] for API 29+'s
 * RELATIVE_PATH column) and the filter itself ([applyLibraryFilter]). No Android runtime is needed;
 * [Uri] is a relaxed mock because [Track] requires one.
 */
class LibraryFilterTest {

    // --- folderFromDataPath (API 26-28: absolute DATA path) ---

    @Test
    fun `folderFromDataPath drops the file name and the emulated volume 0 prefix`() {
        assertThat(folderFromDataPath("/storage/emulated/0/Music/Rec/a.mp3")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromDataPath drops the prefix of a secondary user's emulated volume`() {
        assertThat(folderFromDataPath("/storage/emulated/10/Music/Rec/a.mp3")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromDataPath drops an SD card volume id prefix`() {
        assertThat(folderFromDataPath("/storage/1A2B-3C4D/Music/a.mp3")).isEqualTo("Music/")
    }

    @Test
    fun `folderFromDataPath drops the sdcard alias prefix`() {
        assertThat(folderFromDataPath("/sdcard/Music/a.mp3")).isEqualTo("Music/")
    }

    @Test
    fun `folderFromDataPath gives the same key for the same folder on different volumes`() {
        val emulated = folderFromDataPath("/storage/emulated/0/Music/Rec/a.mp3")
        val sdCard = folderFromDataPath("/storage/1A2B-3C4D/Music/Rec/a.mp3")

        assertThat(sdCard).isEqualTo(emulated)
    }

    @Test
    fun `folderFromDataPath gives the storage root for a file in a volume root`() {
        assertThat(folderFromDataPath("/storage/emulated/0/a.mp3")).isEqualTo("")
        assertThat(folderFromDataPath("/storage/1A2B-3C4D/a.mp3")).isEqualTo("")
        assertThat(folderFromDataPath("/sdcard/a.mp3")).isEqualTo("")
    }

    @Test
    fun `folderFromDataPath gives the storage root for null or blank paths`() {
        assertThat(folderFromDataPath(null)).isEqualTo("")
        assertThat(folderFromDataPath("")).isEqualTo("")
        assertThat(folderFromDataPath("   ")).isEqualTo("")
    }

    @Test
    fun `folderFromDataPath gives the storage root for a bare file name`() {
        assertThat(folderFromDataPath("a.mp3")).isEqualTo("")
    }

    @Test
    fun `folderFromDataPath gives the storage root for an odd path with no storage prefix`() {
        assertThat(folderFromDataPath("/data/x/a.mp3")).isEqualTo("")
    }

    @Test
    fun `folderFromDataPath never throws and always yields a relative folder key`() {
        val oddPaths = listOf(
            "/",
            "//",
            "/storage",
            "/storage/",
            "/storage/emulated",
            "/storage/emulated/",
            "/storage/emulated/0",
            "/storage/emulated/0/",
            "/sdcard",
            "/sdcard/",
            "a/b/",
            "/a/../b/c.mp3",
        )

        for (path in oddPaths) {
            val key = folderFromDataPath(path)
            assertWithMessage("folder key for '$path'").that(key.startsWith("/")).isFalse()
            assertWithMessage("folder key for '$path'").that(key.isEmpty() || key.endsWith("/")).isTrue()
        }
    }

    // --- folderFromRelativePath (API 29+: RELATIVE_PATH) ---

    @Test
    fun `folderFromRelativePath keeps a normal relative folder with its trailing slash`() {
        assertThat(folderFromRelativePath("Music/Rec/")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromRelativePath adds a missing trailing slash`() {
        assertThat(folderFromRelativePath("Music/Rec")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromRelativePath turns backslashes into forward slashes`() {
        assertThat(folderFromRelativePath("Music\\Rec\\")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromRelativePath drops a leading slash`() {
        assertThat(folderFromRelativePath("/Music/Rec/")).isEqualTo("Music/Rec/")
    }

    @Test
    fun `folderFromRelativePath gives the storage root for null, blank or slash-only values`() {
        assertThat(folderFromRelativePath(null)).isEqualTo("")
        assertThat(folderFromRelativePath("")).isEqualTo("")
        assertThat(folderFromRelativePath("   ")).isEqualTo("")
        assertThat(folderFromRelativePath("/")).isEqualTo("")
    }

    // --- applyLibraryFilter: minimum length ---

    @Test
    fun `a track just under the minimum length is hidden`() {
        val justUnder = track(id = 1, durationMs = 29_999)

        val result = applyLibraryFilter(listOf(justUnder), LibraryFilter(minDurationSeconds = 30))

        assertThat(result).isEmpty()
    }

    @Test
    fun `a track exactly at the minimum length is kept`() {
        val exact = track(id = 1, durationMs = 30_000)

        val result = applyLibraryFilter(listOf(exact), LibraryFilter(minDurationSeconds = 30))

        assertThat(result).containsExactly(exact)
    }

    @Test
    fun `a track just over the minimum length is kept`() {
        val justOver = track(id = 1, durationMs = 30_001)

        val result = applyLibraryFilter(listOf(justOver), LibraryFilter(minDurationSeconds = 30))

        assertThat(result).containsExactly(justOver)
    }

    @Test
    fun `the length threshold follows the configured minimum`() {
        val fortySeconds = track(id = 1, durationMs = 40_000)
        val fiftySeconds = track(id = 2, durationMs = 50_000)

        val result = applyLibraryFilter(listOf(fortySeconds, fiftySeconds), LibraryFilter(minDurationSeconds = 45))

        assertThat(result).containsExactly(fiftySeconds)
    }

    @Test
    fun `a minimum of 0 seconds turns the length filter off`() {
        val oneMillisecond = track(id = 1, durationMs = 1)

        val result = applyLibraryFilter(listOf(oneMillisecond), LibraryFilter(minDurationSeconds = 0))

        assertThat(result).containsExactly(oneMillisecond)
    }

    @Test
    fun `a track with an unknown duration is kept by the length filter`() {
        val zeroDuration = track(id = 1, durationMs = 0)
        val negativeDuration = track(id = 2, durationMs = -1)

        val result = applyLibraryFilter(listOf(zeroDuration, negativeDuration), LibraryFilter(minDurationSeconds = 30))

        assertThat(result).containsExactly(zeroDuration, negativeDuration).inOrder()
    }

    // --- applyLibraryFilter: excluded folders ---

    @Test
    fun `a track in an excluded folder is hidden and others are kept`() {
        val inExcluded = track(id = 1, folder = "Music/Rec/")
        val elsewhere = track(id = 2, folder = "Music/")

        val result = applyLibraryFilter(
            listOf(inExcluded, elsewhere),
            LibraryFilter(excludedFolders = setOf("Music/Rec/")),
        )

        assertThat(result).containsExactly(elsewhere)
    }

    @Test
    fun `a track in a subfolder of an excluded folder is hidden`() {
        val subfolder = track(id = 1, folder = "Music/Rec/2024/")

        val result = applyLibraryFilter(listOf(subfolder), LibraryFilter(excludedFolders = setOf("Music/Rec/")))

        assertThat(result).isEmpty()
    }

    @Test
    fun `a folder that only shares a name prefix with an excluded folder is not hidden`() {
        // "Music/Records/" starts with the string "Music/Rec" but is a different folder, not a subfolder.
        val sibling = track(id = 1, folder = "Music/Records/")

        val result = applyLibraryFilter(listOf(sibling), LibraryFilter(excludedFolders = setOf("Music/Rec/")))

        assertThat(result).containsExactly(sibling)
    }

    @Test
    fun `a track in the storage root is not hidden by an unrelated exclusion`() {
        val root = track(id = 1, folder = "")

        val result = applyLibraryFilter(listOf(root), LibraryFilter(excludedFolders = setOf("Music/Rec/")))

        assertThat(result).containsExactly(root)
    }

    @Test
    fun `a blank or root exclusion never hides anything`() {
        val root = track(id = 1, folder = "")
        val music = track(id = 2, folder = "Music/")

        val result = applyLibraryFilter(
            listOf(root, music),
            LibraryFilter(excludedFolders = setOf("", "/", " ")),
        )

        assertThat(result).containsExactly(root, music).inOrder()
    }

    @Test
    fun `an excluded folder without a trailing slash still matches whole segments only`() {
        val inside = track(id = 1, folder = "Music/Rec/2024/")
        val sibling = track(id = 2, folder = "Music/Records/")

        val result = applyLibraryFilter(listOf(inside, sibling), LibraryFilter(excludedFolders = setOf("Music/Rec")))

        assertThat(result).containsExactly(sibling)
    }

    @Test
    fun `a negative minimum length hides nothing`() {
        val short = track(id = 1, folder = "Music/", durationMs = 1_000L)

        val result = applyLibraryFilter(listOf(short), LibraryFilter(minDurationSeconds = -5))

        assertThat(result).containsExactly(short)
    }

    @Test
    fun `folderFromDataPath handles the primary storage alias`() {
        assertThat(folderFromDataPath("/storage/self/primary/Music/Rec/a.mp3")).isEqualTo("Music/Rec/")
    }

    // --- applyLibraryFilter: both filters, empty filter, order ---

    @Test
    fun `both filters apply together`() {
        val longElsewhere = track(id = 1, durationMs = 200_000, folder = "Music/")
        val shortElsewhere = track(id = 2, durationMs = 10_000, folder = "Music/")
        val longExcluded = track(id = 3, durationMs = 200_000, folder = "Music/Rec/")
        val shortExcluded = track(id = 4, durationMs = 10_000, folder = "Music/Rec/")
        val filter = LibraryFilter(minDurationSeconds = 30, excludedFolders = setOf("Music/Rec/"))

        val result = applyLibraryFilter(listOf(longElsewhere, shortElsewhere, longExcluded, shortExcluded), filter)

        assertThat(result).containsExactly(longElsewhere)
    }

    @Test
    fun `an empty filter returns the list unchanged`() {
        val tracks = listOf(
            track(id = 1, durationMs = 1_000, folder = "Music/Rec/"),
            track(id = 2, durationMs = 0, folder = ""),
            track(id = 3, durationMs = 200_000, folder = "Music/"),
        )

        val result = applyLibraryFilter(tracks, LibraryFilter.NONE)

        assertThat(result).containsExactlyElementsIn(tracks).inOrder()
    }

    @Test
    fun `the kept tracks keep their original order`() {
        val first = track(id = 1, durationMs = 200_000, folder = "Music/")
        val hiddenShort = track(id = 2, durationMs = 10_000, folder = "Music/")
        val second = track(id = 3, durationMs = 200_000, folder = "Music/Podcast/")
        val hiddenExcluded = track(id = 4, durationMs = 200_000, folder = "Other/")
        val third = track(id = 5, durationMs = 200_000, folder = "Music/")
        val filter = LibraryFilter(minDurationSeconds = 30, excludedFolders = setOf("Other/"))

        val result = applyLibraryFilter(listOf(first, hiddenShort, second, hiddenExcluded, third), filter)

        assertThat(result).containsExactly(first, second, third).inOrder()
    }

    private fun track(id: Long, durationMs: Long = 180_000L, folder: String = "Music/"): Track = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 2L,
        durationMs = durationMs,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
        folder = folder,
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
