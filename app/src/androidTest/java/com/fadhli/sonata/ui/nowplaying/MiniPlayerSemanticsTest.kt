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
 * On-device checks of what TalkBack sees on the restyled mini-player (3c-0m):
 * the bar is one button stop that reads "Now playing: ...", play/pause is a
 * separate stop with its own label, taps do not cross over, and the play/pause
 * touch target is 48dp. How the bar looks is checked on a device, not here.
 */
class MiniPlayerSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun state(artist: String = "Artist", isPlaying: Boolean = true, isConnected: Boolean = true) =
        PlaybackUiState(
            isConnected = isConnected,
            currentTrack = QueueItem(trackId = 1, title = "Song", artist = artist, album = "Album", artworkUri = null),
            isPlaying = isPlaying,
        )

    private fun show(state: PlaybackUiState, onPlayPause: () -> Unit = {}, onClick: () -> Unit = {}) {
        composeRule.setContent {
            SonataTheme { MiniPlayer(
                    state = state,
                    onPlayPauseClick = onPlayPause,
                    onClick = onClick,
                    onSkipNextClick = {},
                    onSkipPreviousClick = {},
                ) }
        }
    }

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    @Test
    fun bar_isOneButtonStop_withExplicitDescription() {
        show(state())
        composeRule.onNode(hasContentDescription("Now playing: Song, Artist. Open player") and hasRole(Role.Button))
            .assertIsEnabled()
    }

    @Test
    fun bar_withoutArtist_dropsTheArtistFromTheDescription() {
        show(state(artist = ""))
        composeRule.onNodeWithContentDescription("Now playing: Song. Open player").assertIsEnabled()
    }

    @Test
    fun playPause_isItsOwnButtonStop_with48dpTarget() {
        show(state(isPlaying = true))
        composeRule.onNode(hasContentDescription("Pause") and hasRole(Role.Button))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun playPause_readsPlay_whenPaused() {
        show(state(isPlaying = false))
        composeRule.onNodeWithContentDescription("Play").assertIsEnabled()
    }

    @Test
    fun playPause_isDisabled_whileNotConnected() {
        show(state(isConnected = false))
        composeRule.onNodeWithContentDescription("Pause").assertIsNotEnabled()
    }

    @Test
    fun tappingPlayPause_doesNotOpenNowPlaying() {
        var playPauseTaps = 0
        var barTaps = 0
        show(state(), onPlayPause = { playPauseTaps++ }, onClick = { barTaps++ })
        composeRule.onNodeWithContentDescription("Pause").performClick()
        assertThat(playPauseTaps).isEqualTo(1)
        assertThat(barTaps).isEqualTo(0)
    }

    @Test
    fun tappingBar_opensNowPlaying_withoutTogglingPlayback() {
        var playPauseTaps = 0
        var barTaps = 0
        show(state(), onPlayPause = { playPauseTaps++ }, onClick = { barTaps++ })
        composeRule.onNodeWithContentDescription("Now playing: Song, Artist. Open player").performClick()
        assertThat(barTaps).isEqualTo(1)
        assertThat(playPauseTaps).isEqualTo(0)
    }
}
