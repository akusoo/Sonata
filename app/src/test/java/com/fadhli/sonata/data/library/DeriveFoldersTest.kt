package com.fadhli.sonata.data.library

import android.content.ContentUris
import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * [deriveFolders] (grouping by direct songs, counts, name/parent split, representative, sort, stable ids) and
 * [tracksOfFolder] (direct songs only, order, unknown id). Pure functions over [Track] lists, no ContentResolver.
 */
class DeriveFoldersTest {

    @Before
    fun setUp() {
        // Uri.parse / ContentUris are Android statics; stub the factory calls so the plain JVM can build them.
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk<Uri>(relaxed = true)
        mockkStatic(ContentUris::class)
        every { ContentUris.withAppendedId(any(), any()) } answers { fakeUri("content:${secondArg<Long>()}") }
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkStatic(ContentUris::class)
    }

    // ====== deriveFolders: which folders appear ======

    @Test
    fun `deriveFolders lists one folder per path that directly holds songs, with its own count`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/"),
            fakeTrack(id = 2, folder = "Music/"),
            fakeTrack(id = 3, folder = "Music/Live/"),
            fakeTrack(id = 4, folder = "Music/Live/"),
            fakeTrack(id = 5, folder = "Podcasts/"),
        )

        val folders = deriveFolders(tracks)

        assertThat(folders.map { it.path }).containsExactly("Music/", "Music/Live/", "Podcasts/").inOrder()
        assertThat(folders.first { it.path == "Music/" }.trackCount).isEqualTo(2)
        assertThat(folders.first { it.path == "Music/Live/" }.trackCount).isEqualTo(2)
        assertThat(folders.first { it.path == "Podcasts/" }.trackCount).isEqualTo(1)
    }

    @Test
    fun `deriveFolders does not list a parent that holds no songs directly, even when its subfolder does`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/Live/"),
            fakeTrack(id = 2, folder = "Music/Live/"),
        )

        val folders = deriveFolders(tracks)

        assertThat(folders.map { it.path }).containsExactly("Music/Live/")
    }

    @Test
    fun `deriveFolders of an empty library is empty`() {
        assertThat(deriveFolders(emptyList())).isEmpty()
    }

    @Test
    fun `deriveFolders lists only folders present in the list it is given, so a folder the filter removed is absent`() {
        // The library filter runs before this function (on tracks()); a folder whose songs it hid simply
        // is not in the input, and must not reappear here.
        val visibleOnly = listOf(fakeTrack(id = 1, folder = "Music/Keep/"))

        val folders = deriveFolders(visibleOnly)

        assertThat(folders.map { it.path }).containsExactly("Music/Keep/")
        assertThat(folders.map { it.path }).doesNotContain("Music/Hidden/")
    }

    // ====== deriveFolders: counts and duration ======

    @Test
    fun `deriveFolders sums the duration of the direct songs only`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/", durationMs = 180_000L),
            fakeTrack(id = 2, folder = "Music/", durationMs = 240_000L),
            fakeTrack(id = 3, folder = "Music/Live/", durationMs = 300_000L),
        )

        val folders = deriveFolders(tracks)

        assertThat(folders.first { it.path == "Music/" }.durationMs).isEqualTo(420_000L)
        assertThat(folders.first { it.path == "Music/Live/" }.durationMs).isEqualTo(300_000L)
    }

    @Test
    fun `deriveFolders counts a subfolder's songs only under the subfolder`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/"),
            fakeTrack(id = 2, folder = "Music/Live/"),
            fakeTrack(id = 3, folder = "Music/Live/"),
            fakeTrack(id = 4, folder = "Music/Live/"),
        )

        val music = deriveFolders(tracks).first { it.path == "Music/" }

        assertThat(music.trackCount).isEqualTo(1)
    }

    // ====== deriveFolders: name and parent split ======

    @Test
    fun `deriveFolders splits a nested path into its last segment and its parent path`() {
        val folders = deriveFolders(listOf(fakeTrack(id = 1, folder = "Music/Recordings/Live/")))

        val live = folders.single()
        assertThat(live.path).isEqualTo("Music/Recordings/Live/")
        assertThat(live.name).isEqualTo("Live")
        assertThat(live.parentPath).isEqualTo("Music/Recordings/")
    }

    @Test
    fun `deriveFolders names a top-level folder by its only segment, with the storage root as its parent`() {
        val folders = deriveFolders(listOf(fakeTrack(id = 1, folder = "Music/")))

        val music = folders.single()
        assertThat(music.name).isEqualTo("Music")
        assertThat(music.parentPath).isEqualTo("")
    }

    @Test
    fun `deriveFolders gives the storage root an entry with an empty path, empty name and empty parent`() {
        val folders = deriveFolders(listOf(fakeTrack(id = 1, folder = "")))

        val root = folders.single()
        assertThat(root.path).isEqualTo("")
        assertThat(root.name).isEqualTo("")
        assertThat(root.parentPath).isEqualTo("")
        assertThat(root.trackCount).isEqualTo(1)
    }

    // ====== deriveFolders: representative track ======

    @Test
    fun `deriveFolders takes the representative from the folder's own songs, never from a subfolder`() {
        // The subfolder song has the lowest track number in the whole list; it must not represent Music/.
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/", trackNumber = 3),
            fakeTrack(id = 2, folder = "Music/", trackNumber = 2),
            fakeTrack(id = 3, folder = "Music/", trackNumber = 5),
            fakeTrack(id = 4, folder = "Music/Live/", trackNumber = 1),
        )

        val music = deriveFolders(tracks).first { it.path == "Music/" }

        assertThat(setOf(1L, 2L, 3L)).contains(music.representativeTrackId)
        assertThat(music.representativeTrackUri).isEqualTo(tracks.first { it.id == music.representativeTrackId }.contentUri)
    }

    // ====== deriveFolders: order ======

    @Test
    fun `deriveFolders sorts paths case-insensitively, the storage root first, a folder beside its subfolders`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Zebra/"),
            fakeTrack(id = 2, folder = "Music/Live/"),
            fakeTrack(id = 3, folder = "Beta/"),
            fakeTrack(id = 4, folder = "alpha/"),
            fakeTrack(id = 5, folder = "Music/"),
            fakeTrack(id = 6, folder = ""),
        )

        val folders = deriveFolders(tracks)

        // Case-sensitively "Beta/" would come before "alpha/"; case-insensitively it follows it.
        assertThat(folders.map { it.path }).containsExactly(
            "",
            "alpha/",
            "Beta/",
            "Music/",
            "Music/Live/",
            "Zebra/",
        ).inOrder()
    }

    // ====== deriveFolders: stable ids ======

    @Test
    fun `deriveFolders gives each folder the same id from any list, and distinct ids to distinct folders`() {
        val first = deriveFolders(
            listOf(
                fakeTrack(id = 1, folder = "Music/"),
                fakeTrack(id = 2, folder = "Podcasts/"),
            ),
        )
        // Same folders, other songs, other order: the route id must not move with the library contents.
        val second = deriveFolders(
            listOf(
                fakeTrack(id = 9, folder = "Podcasts/"),
                fakeTrack(id = 8, folder = "Music/"),
                fakeTrack(id = 7, folder = "Music/"),
            ),
        )

        val firstIds = first.associate { it.path to it.id }
        val secondIds = second.associate { it.path to it.id }
        assertThat(secondIds).isEqualTo(firstIds)
        assertThat(firstIds.values.toSet()).hasSize(2)
    }

    // ====== tracksOfFolder: direct songs only ======

    @Test
    fun `tracksOfFolder returns only the songs directly in the folder, not a subfolder's`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/", trackNumber = 1),
            fakeTrack(id = 2, folder = "Music/", trackNumber = 2),
            fakeTrack(id = 3, folder = "Music/Live/", trackNumber = 1),
        )
        val musicId = folderIdOf("Music/")

        val result = tracksOfFolder(tracks, musicId)

        assertThat(result.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun `tracksOfFolder of the storage root returns only the root-level songs`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = ""),
            fakeTrack(id = 2, folder = "Music/"),
        )
        val rootId = folderIdOf("")

        val result = tracksOfFolder(tracks, rootId)

        assertThat(result.map { it.id }).containsExactly(1L)
    }

    // ====== tracksOfFolder: order ======

    @Test
    fun `tracksOfFolder sorts by album title case-insensitively, then album id`() {
        // "Zeta" comes first case-sensitively; case-insensitively "alpha" is first.
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/", album = "Zeta", albumId = 1, trackNumber = 1),
            fakeTrack(id = 2, folder = "Music/", album = "alpha", albumId = 2, trackNumber = 1),
            // Two albums titled alike: the lower album id comes first.
            fakeTrack(id = 3, folder = "Music/", album = "Same", albumId = 9, trackNumber = 1),
            fakeTrack(id = 4, folder = "Music/", album = "Same", albumId = 3, trackNumber = 1),
        )
        val musicId = folderIdOf("Music/")

        val result = tracksOfFolder(tracks, musicId)

        // alpha (2), then "Same" album 3 (track 4) before album 9 (track 3), then Zeta (1).
        assertThat(result.map { it.id }).containsExactly(2L, 4L, 3L, 1L).inOrder()
    }

    @Test
    fun `tracksOfFolder orders tracks within an album by track number nulls last, then title, then id`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/", album = "A", albumId = 1, title = "Gamma", trackNumber = 2),
            fakeTrack(id = 2, folder = "Music/", album = "A", albumId = 1, title = "Free", trackNumber = null),
            fakeTrack(id = 3, folder = "Music/", album = "A", albumId = 1, title = "Beta", trackNumber = 1),
            fakeTrack(id = 4, folder = "Music/", album = "A", albumId = 1, title = "beta", trackNumber = 1),
            fakeTrack(id = 5, folder = "Music/", album = "A", albumId = 1, title = "Alpha", trackNumber = 1),
        )
        val musicId = folderIdOf("Music/")

        val result = tracksOfFolder(tracks, musicId)

        // Track 1 first, title case-insensitive (Alpha, then Beta/beta tied by id 3 before 4), then track 2,
        // then the untagged track last.
        assertThat(result.map { it.id }).containsExactly(5L, 3L, 4L, 1L, 2L).inOrder()
    }

    // ====== tracksOfFolder: unknown and empty ======

    @Test
    fun `tracksOfFolder returns empty for an unknown folder id`() {
        val tracks = listOf(fakeTrack(id = 1, folder = "Music/"))

        assertThat(tracksOfFolder(tracks, folderId = 987_654_321L)).isEmpty()
    }

    @Test
    fun `tracksOfFolder of an empty library is empty`() {
        assertThat(tracksOfFolder(emptyList(), folderId = 1L)).isEmpty()
    }

    // ---- fakes

    /**
     * The folder id scheme from the i54-b handoff: the same FNV helper as artists and genres, applied to the
     * folder path. Lets the tracksOfFolder tests name a folder without going through deriveFolders, so they
     * fail on tracksOfFolder itself. If the implementer picks another scheme, change this one helper.
     */
    private fun folderIdOf(path: String): Long = syntheticArtistId(path)

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }

    private fun fakeTrack(
        id: Long,
        folder: String,
        title: String = "Track $id",
        album: String = "Album",
        albumId: Long = 1L,
        durationMs: Long = 180_000L,
        trackNumber: Int? = null,
    ): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1L,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:$albumId"),
        folder = folder,
    )

    // ====== case-variant paths share one id, so they must be one folder ======

    @Test
    fun `deriveFolders merges case-variant paths into one folder with unique ids`() {
        val tracks = listOf(
            fakeTrack(id = 1, folder = "Music/Rock/"),
            fakeTrack(id = 2, folder = "Music/rock/"),
        )

        val result = deriveFolders(tracks)

        assertThat(result).hasSize(1)
        assertThat(result.single().trackCount).isEqualTo(2)
        assertThat(result.map { it.id }.distinct()).hasSize(result.size)
    }
}
