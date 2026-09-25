package com.fadhli.sonata.ui.queue

import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the restyled queue (3c-5c): the two
 * section labels are headings, the current row has no controls, the UP NEXT rows
 * map back to REAL queue indices for tap, remove and move, the handle is a 48dp
 * stop carrying the move actions, and `clear` opens the confirmation dialog whose
 * confirm calls onClear. The drag itself is checked on a device, not here.
 */
class QueueScreenSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val isHeading =
        SemanticsMatcher("is heading") { it.config.getOrNull(SemanticsProperties.Heading) != null }

    private fun item(id: Long, title: String) =
        QueueItem(trackId = id, title = title, artist = "Artist $id", album = "Album", artworkUri = null)

    // Real queue: 0 First, 1 Second (current), 2 Third, 3 Fourth. UP NEXT = Third (real 2), Fourth (real 3).
    private val state = PlaybackUiState(
        isConnected = true,
        currentMediaItemIndex = 1,
        queue = listOf(item(1, "First"), item(2, "Second"), item(3, "Third"), item(4, "Fourth")),
    )

    private fun show(
        onQueueItemClick: (Int) -> Unit = {},
        onReorder: (Int, Int) -> Unit = { _, _ -> },
        onRemove: (Int) -> Unit = {},
        onClear: () -> Unit = {},
    ) {
        composeRule.setContent {
            SonataTheme {
                QueueScreen(
                    state = state,
                    onQueueItemClick = onQueueItemClick,
                    onReorder = onReorder,
                    onRemove = onRemove,
                    onClear = onClear,
                )
            }
        }
    }

    @Test
    fun sectionLabels_areHeadings_inNaturalCase() {
        show()
        composeRule.onNode(hasContentDescription("Now playing") and isHeading).assertExists()
        composeRule.onNode(hasContentDescription("Up next") and isHeading).assertExists()
    }

    @Test
    fun currentRow_showsTheCurrentTrack_only_andItemsBeforeItAreNotListed() {
        show()
        composeRule.onNodeWithText("Second").assertExists()
        assertThat(composeRule.onAllNodes(hasText("First")).fetchSemanticsNodes()).isEmpty()
        // No handle or remove for the current row.
        assertThat(composeRule.onAllNodes(hasContentDescription("Reorder Second")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun upNextTap_usesTheRealQueueIndex() {
        var tapped = -1
        show(onQueueItemClick = { tapped = it })
        composeRule.onNodeWithText("Fourth").performClick()
        assertThat(tapped).isEqualTo(3)
    }

    @Test
    fun upNextRemove_usesTheRealQueueIndex_andNamesTheTrack() {
        var removed = -1
        show(onRemove = { removed = it })
        composeRule.onNode(hasContentDescription("Remove Third from queue") and hasRole(Role.Button)).performClick()
        assertThat(removed).isEqualTo(2)
    }

    @Test
    fun upNextRow_isOneStop_carryingTheMoveActions_mappedToRealIndices() {
        var moved: Pair<Int, Int>? = null
        show(onReorder = { from, to -> moved = from to to })
        // The clickable row merges its handle, so the move actions sit on the row node.
        val third = composeRule.onNodeWithText("Third")
        val actions = third.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        // The first UP NEXT row cannot move up (the current row is not part of the list).
        assertThat(actions.map { it.label }).containsExactly("Move down")
        actions.first { it.label == "Move down" }.action()
        assertThat(moved).isEqualTo(2 to 3)
    }

    @Test
    fun currentRow_isOneStop() {
        show()
        // Title and artist merge into a single node, so "Second" and "Artist 2" are read together.
        val current = composeRule.onNodeWithText("Second").fetchSemanticsNode()
        assertThat(current.config[SemanticsProperties.Text].joinToString { it.text }).contains("Artist 2")
    }

    @Test
    fun clear_opensTheDialog_andConfirmCallsOnClear() {
        var cleared = 0
        show(onClear = { cleared++ })
        composeRule.onNode(hasContentDescription("Clear queue") and hasRole(Role.Button)).performClick()
        composeRule.onNodeWithText("Clear queue?", ignoreCase = true).assertExists()
        composeRule.onNode(hasText("clear") and hasRole(Role.Button)).performClick()
        assertThat(cleared).isEqualTo(1)
    }

    @Test
    fun clear_cancelDoesNotClear() {
        var cleared = 0
        show(onClear = { cleared++ })
        composeRule.onNode(hasContentDescription("Clear queue") and hasRole(Role.Button)).performClick()
        composeRule.onNode(hasText("cancel") and hasRole(Role.Button)).performClick()
        assertThat(cleared).isEqualTo(0)
    }

    @Test
    fun history_sectionIsHiddenWhenEmpty() {
        show()
        assertThat(composeRule.onAllNodes(hasContentDescription("History") and isHeading).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun history_showsAHeadingAndInformationalRows() {
        composeRule.setContent {
            SonataTheme {
                QueueScreen(
                    state = state.copy(history = listOf(item(8, "Played"))),
                    onQueueItemClick = {},
                    onReorder = { _, _ -> },
                    onRemove = {},
                )
            }
        }
        composeRule.onNode(hasContentDescription("History") and isHeading).assertExists()
        val node = composeRule.onNodeWithText("Played").fetchSemanticsNode()
        assertThat(node.config[SemanticsProperties.Text].joinToString { it.text }).contains("Artist 8")
        // Informational: no click action on the row.
        assertThat(node.config.getOrNull(SemanticsActions.OnClick)).isNull()
    }

    @Test
    fun upNext_isCappedAt20_withAMoreLine() {
        val long = List(30) { item(it + 1L, "Song ${it + 1}") }
        composeRule.setContent {
            SonataTheme {
                QueueScreen(
                    state = PlaybackUiState(isConnected = true, currentMediaItemIndex = 0, queue = long),
                    onQueueItemClick = {},
                    onReorder = { _, _ -> },
                    onRemove = {},
                    // Taller than any screen so the lazy list composes every listed row, the "+N more" line included.
                    modifier = Modifier.requiredHeight(3000.dp),
                )
            }
        }
        // 29 up next, 20 listed: rows 2..21 exist, the rest are summarised.
        composeRule.onNodeWithText("+9 more").assertExists()
        assertThat(composeRule.onAllNodes(hasText("Song 25")).fetchSemanticsNodes()).isEmpty()
    }
}
