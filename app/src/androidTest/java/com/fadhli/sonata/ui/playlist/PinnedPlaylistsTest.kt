package com.fadhli.sonata.ui.playlist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import com.fadhli.sonata.R
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks for the wiring of the pinned-playlists UI (3b-5): the
 * section is absent with nothing pinned, tile and row controls are separate
 * actions carrying the right playlist id, and TalkBack sees the labels the
 * spec asks for. The pin logic itself is unit-tested in `PlaylistsViewModelTest`;
 * how the tiles look is checked on the emulator, not here.
 */
class PinnedPlaylistsTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun pinLabel(name: String) = context.getString(R.string.playlist_pin_content_description, name)
    private fun unpinLabel(name: String) = context.getString(R.string.playlist_unpin_content_description, name)

    private val lateShift = PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 1L)
    private val sundayReset = PlaylistEntity(id = 2L, name = "Sunday Reset", createdAt = 2L)
    private val focus = PlaylistEntity(id = 3L, name = "Focus Sessions", createdAt = 3L)

    private val opened = mutableListOf<Long>()
    private val pinned = mutableListOf<Long>()
    private val unpinned = mutableListOf<Long>()

    private fun setScreen(state: PlaylistsUiState) {
        rule.setContent {
            SonataTheme {
                PlaylistsScreen(
                    state = state,
                    onPlaylistClick = { opened += it },
                    onCreateConfirm = {},
                    onRenameConfirm = { _, _ -> },
                    onDeleteConfirm = {},
                    onPinClick = { pinned += it },
                    onUnpinClick = { unpinned += it },
                    modifier = Modifier,
                )
            }
        }
    }

    private fun inSection() = hasAnyAncestor(hasTestTag(PINNED_SECTION_TAG))

    private fun tileUnpin(name: String): SemanticsNodeInteraction =
        rule.onNode(hasContentDescription(unpinLabel(name)) and inSection())

    private fun rowControl(label: String): SemanticsNodeInteraction =
        rule.onNode(hasContentDescription(label) and !inSection())

    private fun loaded(vararg playlists: PlaylistEntity) = PlaylistsUiState.Loaded(playlists.toList())

    // ----- the section: hidden when nothing is pinned -----

    @Test
    fun sectionIsAbsentWhenNothingIsPinned() {
        setScreen(loaded(lateShift, sundayReset))

        rule.onNodeWithText(context.getString(R.string.playlist_pinned_header)).assertDoesNotExist()
        rule.onNodeWithTag(PINNED_SECTION_TAG).assertDoesNotExist()
        // Both rows are there; pin / unpin lives in the overflow sheet now, not on the row.
        rule.onNodeWithText("Late Shift").assertIsDisplayed()
        rule.onNodeWithText("Sunday Reset").assertIsDisplayed()
        rule.onAllNodesWithText(context.getString(R.string.playlist_pin)).assertCountEquals(0)
    }

    @Test
    fun sectionShowsHeaderAndATilePerPinnedPlaylist() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L), sundayReset, focus.copy(pinnedAt = 20L)))

        rule.onNodeWithText(context.getString(R.string.playlist_pinned_header)).assertIsDisplayed()
        rule.onNodeWithTag(PINNED_SECTION_TAG).assertIsDisplayed()
        tileUnpin("Late Shift").assertExists()
        tileUnpin("Focus Sessions").assertExists()
        tileUnpin("Sunday Reset").assertDoesNotExist()
    }

    @Test
    fun tilesAreMostRecentlyPinnedFirst() {
        setScreen(
            loaded(
                lateShift.copy(pinnedAt = 10L),
                sundayReset.copy(pinnedAt = 30L),
                focus.copy(pinnedAt = 20L),
            ),
        )

        val left = { name: String -> tileUnpin(name).getBoundsInRoot().left }
        assertThat(left("Sunday Reset")).isLessThan(left("Focus Sessions"))
        assertThat(left("Focus Sessions")).isLessThan(left("Late Shift"))
    }

    @Test
    fun aNewlyPinnedPlaylistIsScrolledIntoViewEvenWhenTheRowWasScrolledAway() {
        val many = (1L..8L).map { PlaylistEntity(id = it, name = "Mix $it", createdAt = it, pinnedAt = it) }
        var state by mutableStateOf<PlaylistsUiState>(PlaylistsUiState.Loaded(many + lateShift.copy(id = 20L)))
        rule.setContent {
            SonataTheme {
                PlaylistsScreen(
                    state = state,
                    onPlaylistClick = {},
                    onCreateConfirm = {},
                    onRenameConfirm = { _, _ -> },
                    onDeleteConfirm = {},
                    onPinClick = {},
                    onUnpinClick = {},
                )
            }
        }
        // Newest first: Mix 8 ... Mix 1. Scroll the row away from the start.
        rule.onNodeWithTag(PINNED_SECTION_TAG).performScrollToIndex(7)
        rule.waitForIdle()

        // Pin another: it becomes the first tile and must end up on screen.
        state = PlaylistsUiState.Loaded(many + lateShift.copy(id = 20L, pinnedAt = 100L))
        rule.waitForIdle()

        rule.onNode(hasText("Late Shift") and inSection()).assertIsDisplayed()
    }

    @Test
    fun theRowKeepsItsScrollPositionWhenTheSectionScrollsOutOfTheListAndBack() {
        val pinnedMixes = (1L..8L).map { PlaylistEntity(id = it, name = "Mix $it", createdAt = it, pinnedAt = it) }
        val others = (1L..25L).map { PlaylistEntity(id = 100 + it, name = "Other $it", createdAt = it) }
        setScreen(PlaylistsUiState.Loaded(pinnedMixes + others))
        val list = rule.onNode(hasScrollAction() and !hasTestTag(PINNED_SECTION_TAG))

        // Newest first: Mix 8 ... Mix 1. Scroll the row to its far end.
        rule.onNodeWithTag(PINNED_SECTION_TAG).performScrollToIndex(7)
        rule.onNode(hasText("Mix 8") and inSection()).assertDoesNotExist()

        // Far enough down that the section item is disposed, then back up.
        list.performScrollToNode(hasText("Other 25") and !inSection())
        list.performScrollToIndex(0)
        rule.waitForIdle()

        // Still scrolled to the end: not snapped back to the newest pin.
        rule.onNode(hasText("Mix 1") and inSection()).assertExists()
        rule.onNode(hasText("Mix 8") and inSection()).assertDoesNotExist()
    }

    @Test
    fun theLeftEdgeOfTheTileUnpinButtonStillHitsIt() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L)))

        // 2px in from the button's own left edge (inside its 8dp padding).
        tileUnpin("Late Shift").performTouchInput { click(Offset(2f, height / 2f)) }

        assertThat(unpinned).containsExactly(1L)
        assertThat(opened).isEmpty()
    }

    @Test
    fun theFirstPinOnALongListShowsTheSectionAtTheTop() {
        // Long enough to scroll, at the top; then the first playlist is pinned.
        val many = (1L..30L).map { PlaylistEntity(id = it, name = "Mix $it", createdAt = it) }
        var state by mutableStateOf<PlaylistsUiState>(PlaylistsUiState.Loaded(many))
        rule.setContent {
            SonataTheme {
                PlaylistsScreen(
                    state = state,
                    onPlaylistClick = {},
                    onCreateConfirm = {},
                    onRenameConfirm = { _, _ -> },
                    onDeleteConfirm = {},
                    onPinClick = {},
                    onUnpinClick = {},
                )
            }
        }

        state = PlaylistsUiState.Loaded(many.map { if (it.id == 30L) it.copy(pinnedAt = 100L) else it })
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.playlist_pinned_header)).assertIsDisplayed()
        rule.onNode(hasText("Mix 30") and inSection()).assertIsDisplayed()
    }

    @Test
    fun aPinnedPlaylistStaysInTheFullListToo() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L), sundayReset))

        // The tile and the full-list row both show the name; the tile also has its own unpin.
        rule.onAllNodesWithText("Late Shift").assertCountEquals(2)
        rule.onAllNodesWithContentDescription(unpinLabel("Late Shift")).assertCountEquals(1)
    }

    // ----- tile: open, unpin -----

    @Test
    fun tappingATileOpensThatPlaylistAndNothingElse() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L), sundayReset.copy(pinnedAt = 20L)))

        rule.onNode(hasText("Late Shift") and inSection()).performClick()

        assertThat(opened).containsExactly(1L)
        assertThat(unpinned).isEmpty()
    }

    @Test
    fun tileUnpinFiresOnUnpinWithThatIdAndDoesNotOpen() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L), sundayReset.copy(pinnedAt = 20L)))

        tileUnpin("Late Shift").performClick()

        assertThat(unpinned).containsExactly(1L)
        assertThat(opened).isEmpty()
    }

    @Test
    fun tileIsOneStopAndItsUnpinIsAnotherWithMinimumTouchTarget() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L)))

        // The tile + name is one merged clickable node reading as the name...
        val tile = rule.onNode(hasText("Late Shift") and inSection())
        tile.assert(hasClickAction())
        tile.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Button))
        // ...the unpin is a separate clickable, not folded into the tile's node.
        val unpin = tileUnpin("Late Shift")
        unpin.assert(hasClickAction())
        assertThat(unpin.fetchSemanticsNode().id).isNotEqualTo(tile.fetchSemanticsNode().id)
        // Text label, not just a description, and a >= 48dp target.
        unpin.assert(hasText(context.getString(R.string.playlist_unpin)))
        val bounds = unpin.getBoundsInRoot()
        assertThat(bounds.height.value).isAtLeast(47.99f)
        assertThat(bounds.width.value).isAtLeast(47.99f)
    }

    @Test
    fun theHeaderIsAnAccessibilityHeading() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L)))

        rule.onNodeWithText(context.getString(R.string.playlist_pinned_header))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    // ----- rows: pin / unpin live in the overflow sheet -----

    private fun openOverflow(index: Int) {
        rule.onAllNodesWithContentDescription(context.getString(R.string.playlist_overflow_content_description))[index]
            .performClick()
    }

    private fun sheetAction(label: String) = rule.onNode(hasText(label) and !inSection())

    @Test
    fun unpinnedRowOffersPinInTheSheetAndFiresOnPinWithItsIdWithoutOpening() {
        setScreen(loaded(lateShift, sundayReset))

        // Rows are newest first in the real app; here the list order is the given order: index 1 is Sunday Reset.
        openOverflow(1)
        sheetAction(context.getString(R.string.sheet_playlist_pin)).performClick()

        assertThat(pinned).containsExactly(2L)
        assertThat(opened).isEmpty()
        assertThat(unpinned).isEmpty()
    }

    @Test
    fun pinnedRowOffersUnpinInTheSheetAndFiresOnUnpinWithItsId() {
        setScreen(loaded(lateShift.copy(pinnedAt = 10L), sundayReset))

        openOverflow(0)
        sheetAction(context.getString(R.string.sheet_playlist_unpin)).performClick()

        assertThat(unpinned).containsExactly(1L)
        assertThat(pinned).isEmpty()
        assertThat(opened).isEmpty()
    }

    @Test
    fun theOverflowButtonIsSeparateFromTheRowsOpenAction() {
        setScreen(loaded(lateShift))

        val control = rule.onNodeWithContentDescription(context.getString(R.string.playlist_overflow_content_description))
        control.assert(hasClickAction())
        assertThat(control.getBoundsInRoot().height.value).isAtLeast(47.99f)

        // Tapping the name opens; the overflow button doesn't.
        rule.onNode(hasText("Late Shift") and !inSection()).performClick()
        assertThat(opened).containsExactly(1L)
        assertThat(pinned).isEmpty()
    }

    @Test
    fun theSectionAppearsAndDisappearsWithPinState() {
        var state by mutableStateOf<PlaylistsUiState>(loaded(lateShift))
        rule.setContent {
            SonataTheme {
                PlaylistsScreen(
                    state = state,
                    onPlaylistClick = {},
                    onCreateConfirm = {},
                    onRenameConfirm = { _, _ -> },
                    onDeleteConfirm = {},
                    onPinClick = {},
                    onUnpinClick = {},
                )
            }
        }
        rule.onNodeWithTag(PINNED_SECTION_TAG).assertDoesNotExist()

        state = loaded(lateShift.copy(pinnedAt = 10L))
        rule.waitForIdle()

        rule.onNodeWithTag(PINNED_SECTION_TAG).assertIsDisplayed()

        state = loaded(lateShift)
        rule.waitForIdle()

        rule.onNodeWithTag(PINNED_SECTION_TAG).assertDoesNotExist()
    }

    // ----- rename / delete stay in the overflow sheet -----

    @Test
    fun renameAndDeleteLiveInTheRowOverflowSheet() {
        setScreen(loaded(lateShift))

        rule.onNodeWithText(context.getString(R.string.sheet_playlist_rename)).assertDoesNotExist()
        openOverflow(0)

        rule.onNodeWithText(context.getString(R.string.sheet_playlist_rename)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.sheet_playlist_delete)).assertIsDisplayed()
    }

    // ----- the copy -----

    @Test
    fun theCopyIsWhatTheSpecSays() {
        assertThat(context.getString(R.string.playlist_pinned_header)).isEqualTo("pinned")
        assertThat(context.getString(R.string.playlist_pin)).isEqualTo("pin")
        assertThat(context.getString(R.string.playlist_unpin)).isEqualTo("unpin")
        assertThat(pinLabel("Late Shift")).isEqualTo("Pin Late Shift")
        assertThat(unpinLabel("Late Shift")).isEqualTo("Unpin Late Shift")
    }
}
