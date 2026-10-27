package com.fadhli.sonata.ui.library

import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the Library tabs (3c-4): the
 * sub-tab row is a tab group with a selected state, tab switching shows the
 * right content, the sort entry point switches between the icon and the line,
 * `clear` only clears the favorites filter, ledger rows still play on tap
 * without the heart or overflow triggering the row, and the (no-op for now)
 * album and artist taps are reachable and do not crash. How it looks (the
 * underline slide, the press stamp, the grid spacing) is checked on a device.
 */
class LibraryTabsSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private fun track(id: Long, title: String) = Track(
        id = id,
        title = title,
        artist = "Artist $id",
        artistId = id,
        album = "Album $id",
        albumId = id,
        durationMs = 200_000,
        trackNumber = id.toInt(),
        dateAddedSeconds = 1_700_000_000 + id,
        contentUri = Uri.parse("content://media/external/audio/media/$id"),
        albumArtUri = Uri.EMPTY,
    )

    private val album = Album(
        id = 1, title = "First Album", artist = "Album Artist", artistId = 1, trackCount = 3,
        albumArtUri = Uri.EMPTY,
        representativeTrackId = 1,
        representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
    )

    private val artist = Artist(
        id = 1, name = "First Artist", trackCount = 12, albumCount = 2,
        representativeTrackId = 1,
        representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
    )

    private fun show(
        state: LibraryUiState = LibraryUiState.Loaded(listOf(track(1, "First Song"), track(2, "Second Song"))),
        onTrackClick: (Int) -> Unit = {},
        onFavoritesOnlyChange: (Boolean) -> Unit = {},
        onOverflow: (Int) -> Unit = {},
        onSortFilterApply: (SortOrder, SortDirection, Boolean, Int?) -> Unit = { _, _, _, _ -> },
    ) {
        composeRule.setContent {
            SonataTheme {
                LibraryScreen(
                    state = state,
                    albumsState = MutableStateFlow(CollectionUiState.Loaded(listOf(album))),
                    artistsState = MutableStateFlow(CollectionUiState.Loaded(listOf(artist))),
                    genresState = MutableStateFlow(CollectionUiState.Loaded(emptyList())),
                    foldersState = MutableStateFlow(CollectionUiState.Loaded(emptyList())),
                    onTrackClick = onTrackClick,
                    onFavoritesOnlyChange = onFavoritesOnlyChange,
                    onTrackOverflowClick = onOverflow,
                    onSortFilterApply = onSortFilterApply,
                )
            }
        }
    }

    private fun tab(name: String) = composeRule.onNode(hasContentDescription(name) and hasRole(Role.Tab))

    /** What the sheet's apply reported: the four draft choices (i66-b added [minRating]). */
    private data class Applied(
        val sortOrder: SortOrder,
        val direction: SortDirection,
        val favoritesOnly: Boolean,
        val minRating: Int?,
    )

    @Test
    fun subTabs_areTabs_withTracksSelectedFirst() {
        show()
        tab("Tracks").assertIsSelected().assertHeightIsAtLeast(48.dp)
        tab("Albums").assertIsNotSelected().assertHeightIsAtLeast(48.dp)
        tab("Artists").assertIsNotSelected().assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun selectingAlbums_showsTheAlbumGrid() {
        show()
        tab("Albums").performClick()
        tab("Albums").assertIsSelected()
        composeRule.onNodeWithText("First Album").assertExists()
    }

    @Test
    fun selectingArtists_showsRowsWithCounts() {
        show()
        tab("Artists").performClick()
        composeRule.onNodeWithText("First Artist").assertExists()
        composeRule.onNodeWithText("2 albums · 12 tracks").assertExists()
    }

    @Test
    fun albumAndArtistTaps_areReachable_andDoNotCrashWithTheNoOpDefault() {
        show()
        tab("Albums").performClick()
        composeRule.onNode(hasText("First Album")).performClick()
        tab("Artists").performClick()
        composeRule.onNode(hasText("First Artist")).performClick()
    }

    @Test
    fun trackRow_tap_playsThatIndex_andOverflowDoesNotTriggerTheRow() {
        var played = -1
        var overflowed = -1
        show(onTrackClick = { played = it }, onOverflow = { overflowed = it })
        composeRule.onNodeWithText("Second Song").performClick()
        assertThat(played).isEqualTo(1)
        assertThat(overflowed).isEqualTo(-1)

        played = -1
        composeRule.onAllNodes(hasContentDescription("Actions for ", substring = true))[0].performClick()
        assertThat(overflowed).isEqualTo(0)
        assertThat(played).isEqualTo(-1)
    }

    @Test
    fun rows_haveNoInlineHeart() {
        show()
        assertThat(
            composeRule.onAllNodes(
                hasContentDescription("Add to favorites") or hasContentDescription("Remove from favorites"),
            ).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    fun sortIcon_opensTheSortAndFilterSheet_andApplyReportsTheDraft() {
        var applied: Applied? = null
        show(onSortFilterApply = { order, direction, favoritesOnly, minRating ->
            applied = Applied(order, direction, favoritesOnly, minRating)
        })
        composeRule.onNodeWithContentDescription("Sort library").performClick()
        composeRule.onNode(hasContentDescription("Sort & filter")).assertExists()
        composeRule.onNodeWithText("artist").performClick()
        composeRule.onNodeWithText("favorites only").performClick()
        composeRule.onNode(hasText("apply") and hasRole(Role.Button)).performClick()
        assertThat(applied).isEqualTo(Applied(SortOrder.ARTIST, SortDirection.DEFAULT, true, null))
    }

    @Test
    fun sortSheet_ratingSortAndMinimumRating_applyReportsBoth() {
        var applied: Applied? = null
        show(onSortFilterApply = { order, direction, favoritesOnly, minRating ->
            applied = Applied(order, direction, favoritesOnly, minRating)
        })
        composeRule.onNodeWithContentDescription("Sort library").performClick()
        composeRule.onNodeWithText("Rating").performClick()
        composeRule.onNodeWithContentDescription("minimum rating 3 of 5").performClick()
        composeRule.onNode(hasText("apply") and hasRole(Role.Button)).performClick()
        assertThat(applied).isEqualTo(Applied(SortOrder.RATING, SortDirection.DEFAULT, false, 3))
    }

    @Test
    fun minimumRatingRow_hasSixChoices_andTheSelectedOneIsSelected() {
        // With a minimum rating on, the entry line replaces the sort icon; tapping the line opens the sheet.
        show(state = LibraryUiState.Loaded(listOf(track(1, "A")), minRating = 4))
        composeRule.onNode(
            hasContentDescription("Sort by title, a→z. Change sort") and hasRole(Role.Button),
        ).performClick()
        composeRule.onNodeWithContentDescription("minimum rating off").assertIsNotSelected()
        composeRule.onNodeWithContentDescription("minimum rating 4 of 5").assertIsSelected()
        composeRule.onNodeWithContentDescription("minimum rating 1 of 5").assertIsNotSelected()
    }

    @Test
    fun filteredEmpty_byMinimumRating_saysNoSongsMatch_andShowAllClearsTheRating() {
        var applied: Applied? = null
        show(
            state = LibraryUiState.Loaded(
                tracks = emptyList(),
                sortOrder = SortOrder.RATING,
                minRating = 5,
            ),
            onSortFilterApply = { order, direction, favoritesOnly, minRating ->
                applied = Applied(order, direction, favoritesOnly, minRating)
            },
        )
        composeRule.onNodeWithText("No songs match this filter").assertExists()
        composeRule.onNode(hasText("show all tracks") and hasRole(Role.Button)).performClick()
        assertThat(applied).isEqualTo(Applied(SortOrder.RATING, SortDirection.DEFAULT, false, null))
    }

    @Test
    fun sortSheet_resetKeepsTheSheetOpen_andApplyThenReportsTheDefaults() {
        var applied: Applied? = null
        show(
            state = LibraryUiState.Loaded(
                listOf(track(1, "A")),
                sortOrder = SortOrder.DURATION,
                sortDirection = SortDirection.REVERSED,
                favoritesOnly = true,
            ),
            onSortFilterApply = { order, direction, favoritesOnly, minRating ->
                applied = Applied(order, direction, favoritesOnly, minRating)
            },
        )
        composeRule.onNode(hasContentDescription("Sort by duration, longest first. Change sort")).performClick()
        composeRule.onNode(hasText("reset") and hasRole(Role.Button)).performClick()
        composeRule.onNode(hasContentDescription("Sort & filter")).assertExists()
        composeRule.onNode(hasText("apply") and hasRole(Role.Button)).performClick()
        assertThat(applied).isEqualTo(Applied(SortOrder.TITLE, SortDirection.DEFAULT, false, null))
    }

    @Test
    fun pressingARow_doesNotCrash_andStillClicks() {
        var played = -1
        show(onTrackClick = { played = it })
        composeRule.onNodeWithText("First Song").performTouchInput { down(center); up() }
        assertThat(played).isEqualTo(0)
    }

    @Test
    fun sortEntry_isTheIconOnly_whenNothingIsActive() {
        show()
        composeRule.onNodeWithContentDescription("Sort library").assertExists()
        assertThat(
            composeRule.onAllNodes(hasContentDescription("Clear favorites filter")).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    fun sortIcon_sharesTheSubTabRow_whenNothingIsActive() {
        show()
        val tabBounds = tab("Tracks").getBoundsInRoot()
        val iconBounds = composeRule.onNodeWithContentDescription("Sort library").getBoundsInRoot()
        // Same row: the icon's vertical centre falls inside the tab's box, and it is right of the tabs.
        val iconCentreY = (iconBounds.top + iconBounds.bottom) / 2
        assertThat(iconCentreY).isAtLeast(tabBounds.top)
        assertThat(iconCentreY).isAtMost(tabBounds.bottom)
        assertThat(iconBounds.left).isGreaterThan(tabBounds.right)
    }

    @Test
    fun trackRowOverflow_lineUpWithTheSortIcon() {
        show()
        val sortIcon = composeRule.onNodeWithContentDescription("Sort library").getBoundsInRoot()
        val overflow = composeRule.onAllNodes(hasContentDescription("Actions for ", substring = true))[0].getBoundsInRoot()
        // Both are 48dp buttons nudged 12dp right, so their right edges (and their glyphs) share one line.
        assertThat(overflow.right.value).isWithin(0.5f).of(sortIcon.right.value)
    }

    @Test
    fun sortIcon_isGoneFromTheTabRow_onTheAlbumsTab() {
        show()
        tab("Albums").performClick()
        assertThat(
            composeRule.onAllNodes(hasContentDescription("Sort library")).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    fun sortEntry_isTheLine_whenSortIsNotTheDefault() {
        show(state = LibraryUiState.Loaded(listOf(track(1, "A")), sortOrder = SortOrder.DATE_ADDED))
        composeRule.onNode(
            hasContentDescription("Sort by date added, newest first. Change sort") and hasRole(Role.Button),
        ).assertExists()
        assertThat(
            composeRule.onAllNodes(hasContentDescription("Sort library")).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    fun clear_turnsOffOnlyTheFavoritesFilter() {
        var favoritesOnly: Boolean? = null
        show(
            state = LibraryUiState.Loaded(
                tracks = listOf(track(1, "A")),
                favoriteTrackIds = setOf(1L),
                sortOrder = SortOrder.ARTIST,
                favoritesOnly = true,
            ),
            onFavoritesOnlyChange = { favoritesOnly = it },
        )
        composeRule.onNode(hasContentDescription("favorites only")).assertExists()
        composeRule.onNode(hasContentDescription("Clear favorites filter") and hasRole(Role.Button)).performClick()
        assertThat(favoritesOnly).isFalse()
    }
}
