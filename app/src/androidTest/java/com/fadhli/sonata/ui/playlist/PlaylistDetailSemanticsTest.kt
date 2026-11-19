package com.fadhli.sonata.ui.playlist

import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the playlist detail and its edit
 * mode (3c-5b): the edit / done toggle and its labels, that view mode has no
 * drag handle or remove, that edit mode has a 48dp handle per row carrying the
 * move up / move down actions and a `remove` button that names the track, that
 * rows do not play in edit mode, and that unpin appears only when pinned. The
 * drag itself is checked on a device, not here.
 */
class PlaylistDetailSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val uri = Uri.parse("content://media/external/audio/media/1")

    private fun track(id: Long, title: String) = Track(
        id = id, title = title, artist = "Artist", artistId = 1, album = "Album", albumId = 1,
        durationMs = 200_000, trackNumber = id.toInt(), dateAddedSeconds = 0, contentUri = uri, albumArtUri = Uri.EMPTY,
    )

    private val tracks = listOf(track(1, "First Song"), track(2, "Second Song"), track(3, "Third Song"))

    private fun show(
        isPinned: Boolean = false,
        onReorder: (Int, Int) -> Unit = { _, _ -> },
        onTrackClick: (Int) -> Unit = {},
        onRemove: (Long) -> Unit = {},
        onUnpin: () -> Unit = {},
    ) {
        composeRule.setContent {
            SonataTheme {
                PlaylistDetailScreen(
                    state = PlaylistDetailUiState.Loaded("Evening Mix", tracks, isPinned = isPinned, totalDurationMs = 600_000),
                    onReorder = onReorder, onNotFound = {}, onTrackClick = onTrackClick, onRemove = onRemove, onUnpin = onUnpin,
                )
            }
        }
    }

    private fun enterEditMode() {
        composeRule.onNode(hasContentDescription("Edit playlist") and hasRole(Role.Button)).performClick()
    }

    @Test
    fun viewMode_hasNoHandlesAndNoRemove_andARowPlaysFromItsIndex() {
        var played = -1
        show(onTrackClick = { played = it })
        assertThat(composeRule.onAllNodes(hasContentDescription("Reorder Second Song")).fetchSemanticsNodes()).isEmpty()
        assertThat(composeRule.onAllNodes(hasText("Remove")).fetchSemanticsNodes()).isEmpty()
        composeRule.onNodeWithText("Second Song").performClick()
        assertThat(played).isEqualTo(1)
    }

    @Test
    fun editThenDone_togglesTheModeAndTheActionLabels() {
        show()
        enterEditMode()
        composeRule.onNode(hasContentDescription("Done editing") and hasRole(Role.Button)).performClick()
        composeRule.onNode(hasContentDescription("Edit playlist") and hasRole(Role.Button)).assertExists()
    }

    @Test
    fun editMode_handleIs48dp_andCarriesMoveUpAndMoveDown() {
        show()
        enterEditMode()
        val handle = composeRule.onNode(hasContentDescription("Reorder Second Song"))
        handle.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val labels = handle.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertThat(labels).containsExactly("Move up", "Move down")
        // The first row cannot move up, the last cannot move down.
        val first = composeRule.onNode(hasContentDescription("Reorder First Song")).fetchSemanticsNode()
        assertThat(first.config[SemanticsActions.CustomActions].map { it.label }).containsExactly("Move down")
        val last = composeRule.onNode(hasContentDescription("Reorder Third Song")).fetchSemanticsNode()
        assertThat(last.config[SemanticsActions.CustomActions].map { it.label }).containsExactly("Move up")
    }

    @Test
    fun editMode_moveActionsReachOnReorder() {
        var moved: Pair<Int, Int>? = null
        show(onReorder = { from, to -> moved = from to to })
        enterEditMode()
        val actions = composeRule.onNode(hasContentDescription("Reorder Second Song"))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        actions.first { it.label == "Move down" }.action()
        assertThat(moved).isEqualTo(1 to 2)
    }

    @Test
    fun editMode_removeNamesTheTrack_andCallsBack_andRowsDoNotPlay() {
        var removed = -1L
        var played = -1
        show(onRemove = { removed = it }, onTrackClick = { played = it })
        enterEditMode()
        composeRule.onNode(hasContentDescription("Remove Second Song from playlist") and hasRole(Role.Button)).performClick()
        assertThat(removed).isEqualTo(2L)
        composeRule.onNodeWithText("Third Song").performClick()
        assertThat(played).isEqualTo(-1)
    }

    @Test
    fun unpin_showsOnlyWhenPinned() {
        var unpinned = 0
        show(isPinned = true, onUnpin = { unpinned++ })
        composeRule.onNode(hasContentDescription("Unpin Evening Mix") and hasRole(Role.Button)).performClick()
        assertThat(unpinned).isEqualTo(1)
    }

    @Test
    fun unpin_isAbsentWhenNotPinned() {
        show(isPinned = false)
        assertThat(composeRule.onAllNodes(hasContentDescription("Unpin Evening Mix")).fetchSemanticsNodes()).isEmpty()
    }
}
