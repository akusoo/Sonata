package com.fadhli.sonata.ui.nowplaying

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the restyled Now Playing (3c-6):
 * the title is a heading read in natural case, play/pause carries its label,
 * disabled state and 62dp target, queue and save are buttons, save reads the
 * favorite descriptions (not the glyphs), and taps reach the right callbacks.
 * How the screen looks is checked on a device, not here.
 */
class NowPlayingSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val isHeading =
        SemanticsMatcher("is heading") { it.config.getOrNull(SemanticsProperties.Heading) != null }

    private fun show(
        isPlaying: Boolean = true,
        isConnected: Boolean = true,
        isFavorite: Boolean = false,
        hasTrack: Boolean = true,
        onPlayPause: () -> Unit = {},
        onQueue: () -> Unit = {},
        onToggleFavorite: () -> Unit = {},
    ) {
        composeRule.setContent {
            SonataTheme {
                NowPlayingScreen(
                    state = NowPlayingUiState(
                        playback = PlaybackUiState(
                            isConnected = isConnected,
                            currentTrack = if (hasTrack) QueueItem(1, "Song Title", "Artist Name", "Album", null) else null,
                            isPlaying = isPlaying,
                            currentPositionMs = 118_000,
                            durationMs = 312_000,
                        ),
                        isCurrentTrackFavorite = isFavorite,
                    ),
                    onPlayPauseClick = onPlayPause,
                    onSkipNextClick = {},
                    onSkipPreviousClick = {},
                    onSeek = {},
                    onShuffleClick = {},
                    onRepeatClick = {},
                    onToggleFavoriteClick = onToggleFavorite,
                    onQueueClick = onQueue,
                )
            }
        }
    }

    @Test
    fun title_isAHeading_readInNaturalCase() {
        show()
        composeRule.onNode(hasContentDescription("Song Title") and isHeading).assertExists()
    }

    @Test
    fun playPause_isAButton_with62dpTarget_andReadsPause_whilePlaying() {
        show(isPlaying = true)
        composeRule.onNode(hasContentDescription("Pause") and hasRole(Role.Button))
            .assertWidthIsAtLeast(62.dp)
            .assertHeightIsAtLeast(62.dp)
    }

    @Test
    fun playPause_readsPlay_whenPaused() {
        show(isPlaying = false)
        composeRule.onNodeWithContentDescription("Play").assertIsEnabled()
    }

    @Test
    fun playPause_isDisabled_whileNotConnected() {
        show(isConnected = false)
        composeRule.onNodeWithContentDescription("Pause").assertIsNotEnabled()
    }

    @Test
    fun queueLink_isAButton_andOpensTheQueue() {
        var opened = 0
        show(onQueue = { opened++ })
        composeRule.onNode(hasContentDescription("queue") and hasRole(Role.Button)).performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun saveLink_readsTheFavoriteDescriptions_andToggles() {
        var toggles = 0
        show(isFavorite = false, onToggleFavorite = { toggles++ })
        composeRule.onNode(hasContentDescription("Add to favorites") and hasRole(Role.Button)).performClick()
        assertThat(toggles).isEqualTo(1)
    }

    @Test
    fun saveLink_whenSaved_readsRemoveFromFavorites() {
        show(isFavorite = true)
        composeRule.onNode(hasContentDescription("Remove from favorites") and hasRole(Role.Button)).assertExists()
    }

    @Test
    fun saveLink_isHidden_withoutATrack() {
        show(hasTrack = false)
        assertThat(
            composeRule.onAllNodes(hasContentDescription("Add to favorites")).fetchSemanticsNodes(),
        ).isEmpty()
    }
}
