package com.fadhli.sonata.ui.nowplaying

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.theme.SonataTheme
import org.junit.Rule
import org.junit.Test

/**
 * The 3b-4 short-screen fix: on a 360x640dp screen the transport controls
 * used to be pushed off-screen. The art now gives up height instead; at a very
 * large font the screen falls back to scrolling. Since 3c-6 the transport is
 * one row (shuffle, previous, play/pause, next, repeat) with the queue and
 * save links under it, so those are checked here too.
 */
class NowPlayingShortScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun setScreen(fontScale: Float) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SonataTheme {
                    Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                        NowPlayingScreen(
                            state = NowPlayingUiState(
                                playback = PlaybackUiState(
                                    isConnected = true,
                                    currentTrack = QueueItem(1, "A Fairly Long Track Title", "Artist Name", "Album", null),
                                    isPlaying = false,
                                    currentPositionMs = 83_000,
                                    durationMs = 225_000,
                                ),
                                isCurrentTrackFavorite = false,
                            ),
                            onPlayPauseClick = {}, onSkipNextClick = {}, onSkipPreviousClick = {}, onSeek = {},
                            onShuffleClick = {}, onRepeatClick = {}, onToggleFavoriteClick = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun everyControlIsOnScreenAt360x640WithDefaultFont() {
        setScreen(fontScale = 1f)
        rule.onNodeWithContentDescription("Play").assertIsDisplayed()
        rule.onNodeWithContentDescription("Previous track").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next track").assertIsDisplayed()
        rule.onNodeWithContentDescription("Shuffle, off").assertIsDisplayed()
        rule.onNodeWithContentDescription("Repeat, off").assertIsDisplayed()
        rule.onNodeWithContentDescription("Playback position").assertIsDisplayed()
        rule.onNodeWithContentDescription("queue").assertIsDisplayed()
        rule.onNodeWithContentDescription("Add to favorites").assertIsDisplayed()
    }

    @Test
    fun everyControlIsReachableAt360x640WithLargestFont() {
        setScreen(fontScale = 2f)
        // Art is at its floor here and the content is taller than the screen,
        // so the tail of the controls scrolls into view.
        rule.onNodeWithContentDescription("Playback position").assertIsDisplayed()
        rule.onNodeWithContentDescription("Shuffle, off").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Repeat, off").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("queue").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Add to favorites").performScrollTo().assertIsDisplayed()
    }
}
