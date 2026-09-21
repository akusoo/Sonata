package com.fadhli.sonata.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.navigation.NavTab
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the Concept C headers (3c-0): the
 * nav row's tab role and selected state, the Search Field's button role and
 * clear control, the back links' labels, and the 48dp touch targets. How the
 * headers look is checked on a device, not here.
 */
class ScreenHeaderSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    /** The nav link named [name]; on the Library screen the title's description is "Library" too, hence the role. */
    private fun tab(name: String) =
        composeRule.onNode(hasContentDescription(name) and hasRole(Role.Tab))

    @Test
    fun navRow_marksActiveTabSelected_withTabRole() {
        composeRule.setContent {
            SonataTheme {
                NavHeader(
                    title = "Library",
                    ghostWord = "STACK",
                    activeTab = NavTab.LIBRARY,
                    onTabClick = {},
                    searchField = {},
                )
            }
        }
        tab("Library").assertIsSelected().assert(hasRole(Role.Tab))
        tab("Lists").assertIsNotSelected().assert(hasRole(Role.Tab))
    }

    @Test
    fun navRow_onSearch_hasNoSelectedTab() {
        composeRule.setContent {
            SonataTheme {
                NavHeader("Search", "FIND", activeTab = null, onTabClick = {}, searchField = {})
            }
        }
        // "Library" is also the natural-case title's description on the Library screen, but here the
        // title is "Search", so each of these is the tab.
        tab("Library").assertIsNotSelected()
        tab("Lists").assertIsNotSelected()
    }

    @Test
    fun navRow_tabsClickAndKeep48dpTargets() {
        var clicked: NavTab? = null
        composeRule.setContent {
            SonataTheme {
                NavHeader("Playlists", "LOOSE", NavTab.LISTS, onTabClick = { clicked = it }, searchField = {})
            }
        }
        tab("Library")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertThat(clicked).isEqualTo(NavTab.LIBRARY)
    }

    @Test
    fun idleSearchField_isOneButtonWithSearchLibraryLabel() {
        var clicks = 0
        composeRule.setContent {
            SonataTheme { SearchField(query = "", active = false, onQueryChange = {}, onClick = { clicks++ }) }
        }
        composeRule.onNodeWithContentDescription("Search library")
            .assert(hasRole(Role.Button))
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun activeSearchField_showsClearOnlyWhenQueryNonEmpty_andClearEmptiesIt() {
        var query by mutableStateOf("")
        composeRule.setContent {
            SonataTheme {
                SearchField(query = query, active = true, onQueryChange = { query = it }, onClick = {})
            }
        }
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()

        query = "vane"
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Clear search")
            .assert(hasRole(Role.Button))
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertThat(query).isEmpty()
    }

    @Test
    fun backHeader_exposesDestinationLabel_asButton() {
        var backs = 0
        composeRule.setContent {
            SonataTheme {
                BackHeader(
                    label = "‹ lists",
                    contentDescription = "Back to Playlists",
                    onBackClick = { backs++ },
                    ghostWord = "ORDER",
                    title = null,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Back to Playlists")
            .assert(hasRole(Role.Button))
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun ghostWord_isHiddenFromTalkBack() {
        composeRule.setContent {
            SonataTheme {
                BackHeader("‹ lists", "Back to Playlists", onBackClick = {}, ghostWord = "ORDER", title = null)
            }
        }
        // clearAndSetSemantics {} leaves neither a description nor text: not even the unmerged tree has it.
        composeRule.onNodeWithText("ORDER", useUnmergedTree = true).assertDoesNotExist()
    }
}

