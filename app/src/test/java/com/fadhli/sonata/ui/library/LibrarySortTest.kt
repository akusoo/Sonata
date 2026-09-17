package com.fadhli.sonata.ui.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import org.junit.Test

/**
 * Covers [sortAndFilterTracks]'s pure sort/filter logic: each [SortOrder] in
 * isolation (with shuffled input so a no-op passthrough fails), the
 * [favoritesOnly] filter on its own, empty input, deterministic tie-breaking
 * on the sort key, and every ([SortOrder], favoritesOnly) combination.
 */
class LibrarySortTest {

    init {
        // Mock Uri.parse since it's not available in unit tests (no Android framework)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private fun createFakeTrack(
        id: Long,
        title: String,
        artist: String = "Artist $id",
        album: String = "Album $id",
        dateAddedSeconds: Long = 1234567890 + id * 10,
        durationMs: Long = 180000,
    ): Track {
        return Track(
            id = id,
            title = title,
            artist = artist,
            artistId = 10 + id,
            album = album,
            albumId = 100 + id,
            durationMs = durationMs,
            trackNumber = id.toInt(),
            dateAddedSeconds = dateAddedSeconds,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    // ========== One sort order at a time, isolated (shuffled input) ==========

    @Test
    fun `sortAndFilterTracks with TITLE sorts ascending case-insensitive`() {
        val track1 = createFakeTrack(1, title = "banana", artist = "Zeta", album = "Mango")
        val track2 = createFakeTrack(2, title = "Apple", artist = "Alpha", album = "Kiwi")
        val track3 = createFakeTrack(3, title = "CHERRY", artist = "Mid", album = "Zucchini")

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.TITLE,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with ARTIST sorts ascending case-insensitive`() {
        val track1 = createFakeTrack(1, title = "Track A", artist = "Zeta")
        val track2 = createFakeTrack(2, title = "Track B", artist = "alpha")
        val track3 = createFakeTrack(3, title = "Track C", artist = "Mid")

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.ARTIST,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with ALBUM sorts ascending case-insensitive`() {
        val track1 = createFakeTrack(1, title = "Track A", album = "Mango")
        val track2 = createFakeTrack(2, title = "Track B", album = "kiwi")
        val track3 = createFakeTrack(3, title = "Track C", album = "Zucchini")

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.ALBUM,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with DATE_ADDED sorts newest first`() {
        val track1 = createFakeTrack(1, title = "Track A", dateAddedSeconds = 100)
        val track2 = createFakeTrack(2, title = "Track B", dateAddedSeconds = 300)
        val track3 = createFakeTrack(3, title = "Track C", dateAddedSeconds = 200)

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.DATE_ADDED,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with DURATION sorts shortest first`() {
        val track1 = createFakeTrack(1, title = "Track A", durationMs = 300000)
        val track2 = createFakeTrack(2, title = "Track B", durationMs = 100000)
        val track3 = createFakeTrack(3, title = "Track C", durationMs = 200000)

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.DURATION,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    // ========== favoritesOnly on its own ==========

    @Test
    fun `sortAndFilterTracks with favoritesOnly true keeps only favorited tracks`() {
        val track1 = createFakeTrack(1, title = "Alpha")
        val track2 = createFakeTrack(2, title = "Bravo")
        val track3 = createFakeTrack(3, title = "Charlie")

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = setOf(1L, 3L),
            sortOrder = SortOrder.TITLE,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with favoritesOnly false keeps all tracks`() {
        val track1 = createFakeTrack(1, title = "Alpha")
        val track2 = createFakeTrack(2, title = "Bravo")
        val track3 = createFakeTrack(3, title = "Charlie")

        val result = sortAndFilterTracks(
            tracks = listOf(track1, track2, track3),
            favoriteTrackIds = setOf(1L, 3L),
            sortOrder = SortOrder.TITLE,
            favoritesOnly = false,
        )

        assertThat(result.map { it.id }).containsExactly(1L, 2L, 3L).inOrder()
    }

    // ========== Edge cases ==========

    @Test
    fun `sortAndFilterTracks with empty input returns empty list`() {
        val result = sortAndFilterTracks(
            tracks = emptyList(),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.TITLE,
            favoritesOnly = false,
        )

        assertThat(result).isEmpty()
    }

    @Test
    fun `sortAndFilterTracks breaks title ties by ascending track id deterministically`() {
        val trackA = createFakeTrack(5, title = "Same")
        val trackB = createFakeTrack(9, title = "Zzz")
        val trackC = createFakeTrack(2, title = "Same")

        // Shuffled input, unrelated to expected output order.
        val result = sortAndFilterTracks(
            tracks = listOf(trackB, trackA, trackC),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.TITLE,
            favoritesOnly = false,
        )

        // Both "Same" tracks tie on title; tie-break is ascending id (2
        // before 5), then "Zzz" (id 9) sorts after both.
        assertThat(result.map { it.id }).containsExactly(2L, 5L, 9L).inOrder()
    }

    // ========== favoritesOnly combined with each SortOrder ==========

    private val comboTrack1 = createFakeTrack(
        1,
        title = "Zulu",
        artist = "Zebra",
        album = "Zeta",
        dateAddedSeconds = 100,
        durationMs = 300000,
    )
    private val comboTrack2 = createFakeTrack(
        2,
        title = "Mno",
        artist = "Mmm",
        album = "Mid",
        dateAddedSeconds = 250,
        durationMs = 200000,
    )
    private val comboTrack3 = createFakeTrack(
        3,
        title = "Nop",
        artist = "Nnn",
        album = "Nid",
        dateAddedSeconds = 200,
        durationMs = 150000,
    )
    private val comboTrack4 = createFakeTrack(
        4,
        title = "Alpha",
        artist = "Alpha",
        album = "Alpha",
        dateAddedSeconds = 500,
        durationMs = 50000,
    )

    // Favorited ids are 1 and 4 (id2, id3 are not favorited). Their natural
    // list order is [1, 4]; every sort order below flips it to [4, 1], so a
    // filter-without-sort (or sort-without-filter) implementation fails.
    private val comboTracks = listOf(comboTrack1, comboTrack2, comboTrack3, comboTrack4)
    private val comboFavoriteIds = setOf(1L, 4L)

    @Test
    fun `sortAndFilterTracks with favoritesOnly and TITLE filters then sorts`() {
        val result = sortAndFilterTracks(
            tracks = comboTracks,
            favoriteTrackIds = comboFavoriteIds,
            sortOrder = SortOrder.TITLE,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(4L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with favoritesOnly and ARTIST filters then sorts`() {
        val result = sortAndFilterTracks(
            tracks = comboTracks,
            favoriteTrackIds = comboFavoriteIds,
            sortOrder = SortOrder.ARTIST,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(4L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with favoritesOnly and ALBUM filters then sorts`() {
        val result = sortAndFilterTracks(
            tracks = comboTracks,
            favoriteTrackIds = comboFavoriteIds,
            sortOrder = SortOrder.ALBUM,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(4L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with favoritesOnly and DATE_ADDED filters then sorts`() {
        val result = sortAndFilterTracks(
            tracks = comboTracks,
            favoriteTrackIds = comboFavoriteIds,
            sortOrder = SortOrder.DATE_ADDED,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(4L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with favoritesOnly and DURATION filters then sorts`() {
        val result = sortAndFilterTracks(
            tracks = comboTracks,
            favoriteTrackIds = comboFavoriteIds,
            sortOrder = SortOrder.DURATION,
            favoritesOnly = true,
        )

        assertThat(result.map { it.id }).containsExactly(4L, 1L).inOrder()
    }
}
