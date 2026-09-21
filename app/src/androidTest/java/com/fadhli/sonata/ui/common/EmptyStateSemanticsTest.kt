package com.fadhli.sonata.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the Empty Block and the loader
 * caption (3c-1-2): the headline is a heading read in natural case, the action
 * is a 48dp button, the icon is silent, and a loader caption replaces
 * "Loading" as the description. How they look is checked on a device, not here.
 */
class EmptyStateSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val isHeading =
        SemanticsMatcher("is heading") { it.config.getOrNull(SemanticsProperties.Heading) != null }

    private fun show(onAction: (() -> Unit)? = {}, actionLabel: String? = "grant access") {
        composeRule.setContent {
            SonataTheme {
                EmptyState(
                    icon = Icons.Filled.MusicOff,
                    title = "Library access needed",
                    body = "Grant access to continue.",
                    actionLabel = actionLabel,
                    onAction = onAction,
                )
            }
        }
    }

    @Test
    fun headline_isAHeading_readInNaturalCase() {
        show()
        composeRule.onNode(hasContentDescription("Library access needed") and isHeading).assertExists()
    }

    @Test
    fun action_isAButton_with48dpTarget_andClicks() {
        var clicks = 0
        show(onAction = { clicks++ })
        composeRule.onNode(hasRole(Role.Button))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun withoutAction_thereIsNoButton() {
        show(onAction = null, actionLabel = null)
        assertThat(composeRule.onAllNodes(hasRole(Role.Button)).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun icon_isSilent() {
        show()
        // Only the headline, body and button label are announced; the icon has no description at all.
        composeRule.onNodeWithText("Grant access to continue.").assertExists()
        assertThat(
            composeRule.onAllNodes(SemanticsMatcher("has an Image role") {
                it.config.getOrNull(SemanticsProperties.Role) == Role.Image
            }).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    fun loaderCaption_replacesLoadingAsTheDescription() {
        composeRule.setContent {
            SonataTheme { LoadingIndicator(caption = "scanning your library…") }
        }
        composeRule.onNodeWithContentDescription("scanning your library…").assertExists()
    }

    @Test
    fun loaderWithoutCaption_readsLoading() {
        composeRule.setContent { SonataTheme { LoadingIndicator() } }
        composeRule.onNodeWithContentDescription("Loading").assertExists()
    }
}
