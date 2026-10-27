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

    // ========== Rating order (i66-b) ==========
    //
    // Rated tracks first, highest rating first; ties on the lowercase title, then ascending id. Unrated
    // tracks come after every rated one, in lowercase title order. REVERSED reverses the rated part only
    // (the exact reverse of the rated order, so lowest rating first); unrated tracks stay last in title order.

    private val ratingTracks = listOf(
        createFakeTrack(3, title = "Cherry"),   // unrated
        createFakeTrack(6, title = "Elder"),    // 1 star
        createFakeTrack(1, title = "Mango"),    // 3 stars
        createFakeTrack(5, title = "banana"),   // unrated
        createFakeTrack(4, title = "Date"),     // 5 stars
        createFakeTrack(2, title = "apple"),    // 5 stars
    )
    private val ratingTrackRatings = mapOf(1L to 3, 2L to 5, 4L to 5, 6L to 1)

    @Test
    fun `sortAndFilterTracks with RATING puts the highest rating first and unrated tracks last`() {
        val result = sortAndFilterTracks(
            tracks = ratingTracks,
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = ratingTrackRatings,
        )

        // 5 stars: apple (2) before Date (4), lowercase title. Then Mango (3 stars), Elder (1 star).
        // Then the unrated: banana (5) before Cherry (3).
        assertThat(result.map { it.id }).containsExactly(2L, 4L, 1L, 6L, 5L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with RATING breaks rating ties by lowercase title then ascending id`() {
        val result = sortAndFilterTracks(
            tracks = listOf(
                createFakeTrack(9, title = "Banana"),
                createFakeTrack(1, title = "Aardvark"),
                createFakeTrack(7, title = "apple"),
                createFakeTrack(3, title = "Apple"),
            ),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = mapOf(3L to 5, 7L to 5, 9L to 5, 1L to 4),
        )

        // 5 stars first: "Apple" and "apple" tie case-insensitively, so id 3 before id 7, then "Banana".
        // Aardvark has only 4 stars, so it comes last despite its title sorting first. A case-sensitive
        // compare would put "Banana" before "apple".
        assertThat(result.map { it.id }).containsExactly(3L, 7L, 9L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with RATING and no rated tracks is lowercase title order`() {
        val result = sortAndFilterTracks(
            tracks = listOf(
                createFakeTrack(1, title = "Zulu"),
                createFakeTrack(6, title = "Mid"),
                createFakeTrack(2, title = "alpha"),
                createFakeTrack(3, title = "Mid"),
            ),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = emptyMap(),
        )

        // Unrated, so title order; the two "Mid" tracks tie on title and fall back to ascending id.
        assertThat(result.map { it.id }).containsExactly(2L, 3L, 6L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with RATING and empty input returns empty list`() {
        val result = sortAndFilterTracks(
            tracks = emptyList(),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = emptyMap(),
        )

        assertThat(result).isEmpty()
    }

    @Test
    fun `sortAndFilterTracks with RATING and a single rated track returns that track`() {
        val result = sortAndFilterTracks(
            tracks = listOf(createFakeTrack(4, title = "Solo")),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = mapOf(4L to 2),
        )

        assertThat(result.map { it.id }).containsExactly(4L)
    }

    @Test
    fun `sortAndFilterTracks with RATING ignores ratings for tracks not in the library`() {
        // Rating 99 belongs to a track whose file was deleted: it must not appear in the output.
        val result = sortAndFilterTracks(
            tracks = listOf(createFakeTrack(1, title = "Alpha"), createFakeTrack(2, title = "Bravo")),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            ratings = mapOf(99L to 5, 2L to 4),
        )

        assertThat(result.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with RATING and REVERSED puts the lowest rating first and keeps unrated tracks last`() {
        val result = sortAndFilterTracks(
            tracks = ratingTracks,
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            direction = SortDirection.REVERSED,
            ratings = ratingTrackRatings,
        )

        // The rated part is reversed: the exact reverse of 2, 4, 1, 6 is 6, 1, 4, 2. The unrated tracks
        // do not reverse; they stay last in title order (banana, then Cherry).
        assertThat(result.map { it.id }).containsExactly(6L, 1L, 4L, 2L, 5L, 3L).inOrder()
    }

    @Test
    fun `sortAndFilterTracks with RATING and REVERSED leaves all-unrated tracks in title order`() {
        val result = sortAndFilterTracks(
            tracks = listOf(
                createFakeTrack(1, title = "Zulu"),
                createFakeTrack(2, title = "alpha"),
                createFakeTrack(3, title = "Mid"),
            ),
            favoriteTrackIds = emptySet(),
            sortOrder = SortOrder.RATING,
            favoritesOnly = false,
            direction = SortDirection.REVERSED,
            ratings = emptyMap(),
        )

        // Nothing is rated, so there is no rated part to reverse: unrated stays in title order.
        assertThat(result.map { it.id }).containsExactly(2L, 3L, 1L).inOrder()
    }

    // ========== Minimum rating filter (i66-b) ==========
    //
    // Six tracks: 1 star, 2 stars, 3 stars, unrated, 4 stars, 5 stars. Shuffled input, TITLE sort, so the
    // filter alone decides what is left and in which order.

    private val minRatingTracks = listOf(
        createFakeTrack(1, title = "Alpha"),
        createFakeTrack(2, title = "Bravo"),
        createFakeTrack(3, title = "Charlie"),
        createFakeTrack(4, title = "Delta"),
        createFakeTrack(5, title = "Echo"),
        createFakeTrack(6, title = "Foxtrot"),
    ).reversed()
    private val minRatingRatings = mapOf(1L to 1, 2L to 2, 3L to 3, 5L to 4, 6L to 5)

    private fun sortedIdsWithMinRating(
        minRating: Int?,
        favoriteTrackIds: Set<Long> = emptySet(),
        sortOrder: SortOrder = SortOrder.TITLE,
        ratings: Map<Long, Int> = minRatingRatings,
    ): List<Long> = sortAndFilterTracks(
        tracks = minRatingTracks,
        favoriteTrackIds = favoriteTrackIds,
        sortOrder = sortOrder,
        favoritesOnly = favoriteTrackIds.isNotEmpty(),
        ratings = ratings,
        minRating = minRating,
    ).map { it.id }

    @Test
    fun `minRating 3 keeps tracks rated 3 or more and hides unrated and 1 or 2 star tracks`() {
        assertThat(sortedIdsWithMinRating(minRating = 3)).containsExactly(3L, 5L, 6L).inOrder()
    }

    @Test
    fun `minRating 1 keeps every rated track and hides only the unrated one`() {
        assertThat(sortedIdsWithMinRating(minRating = 1)).containsExactly(1L, 2L, 3L, 5L, 6L).inOrder()
    }

    @Test
    fun `minRating 5 keeps only the 5 star track`() {
        assertThat(sortedIdsWithMinRating(minRating = 5)).containsExactly(6L).inOrder()
    }

    @Test
    fun `minRating off keeps every track, unrated included`() {
        assertThat(sortedIdsWithMinRating(minRating = null))
            .containsExactly(1L, 2L, 3L, 4L, 5L, 6L).inOrder()
    }

    @Test
    fun `minRating that matches no track returns empty list`() {
        // No track is rated 5, so a minimum of 5 leaves nothing.
        val result = sortedIdsWithMinRating(minRating = 5, ratings = mapOf(1L to 1, 2L to 4))

        assertThat(result).isEmpty()
    }

    @Test
    fun `minRating with no ratings at all hides every track`() {
        // The fresh-install case: nothing is rated, so a minimum rating shows nothing.
        assertThat(sortedIdsWithMinRating(minRating = 1, ratings = emptyMap())).isEmpty()
    }

    @Test
    fun `minRating combines with favoritesOnly as AND, not OR`() {
        // Favorites alone: 2, 3, 4. Minimum 3 alone: 3, 5, 6. Both: only 3 is in both sets.
        val result = sortedIdsWithMinRating(minRating = 3, favoriteTrackIds = setOf(2L, 3L, 4L))

        assertThat(result).containsExactly(3L).inOrder()
    }

    @Test
    fun `minRating and favoritesOnly filter first, then RATING sorts the rest`() {
        // Favorites 1, 3, 5, 6 with minimum 3 leaves 3 (3 stars), 5 (4 stars), 6 (5 stars): by rating, 6, 5, 3.
        val result = sortedIdsWithMinRating(
            minRating = 3,
            favoriteTrackIds = setOf(1L, 3L, 5L, 6L),
            sortOrder = SortOrder.RATING,
        )

        assertThat(result).containsExactly(6L, 5L, 3L).inOrder()
    }
}
