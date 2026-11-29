package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.screenshot.ScreenshotFixtures.albums
import com.fadhli.sonata.screenshot.ScreenshotFixtures.artists
import com.fadhli.sonata.screenshot.ScreenshotFixtures.folders
import com.fadhli.sonata.screenshot.ScreenshotFixtures.genres
import com.fadhli.sonata.screenshot.ScreenshotFixtures.tracks
import com.fadhli.sonata.ui.library.CollectionUiState
import com.fadhli.sonata.ui.library.LibraryScreen
import com.fadhli.sonata.ui.library.LibraryUiState
import com.fadhli.sonata.ui.theme.SonataPaper
import com.fadhli.sonata.ui.theme.SonataTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Library Tracks tab with both quick-access strips (i57) at 360dp, the narrowest phone: the "on this day" strip
 * sits under "most played" and must keep the same tiles and spacing there. The 390dp case is in [ScreenshotTest].
 * The listens behind "on this day" are fixture data for this test only; the app never ships made-up history.
 * Same capture rules as [ScreenshotTest]: paused clock, one settled frame, same threshold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class OnThisDayScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    private fun shoot(name: String, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                SonataTheme {
                    Box(Modifier.fillMaxSize().background(SonataPaper)) { content() }
                }
            }
        }
        // Fixed virtual time so the strips' press and load animations sit on one frame.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    @Test
    fun library_tracks_mostPlayed_onThisDay_360() = shoot("library_tracks_most_played_on_this_day_360") {
        LibraryScreen(
            state = LibraryUiState.Loaded(tracks, setOf(1L, 3L)),
            albumsState = MutableStateFlow(CollectionUiState.Loaded(albums)),
            artistsState = MutableStateFlow(CollectionUiState.Loaded(artists)),
            genresState = MutableStateFlow(CollectionUiState.Loaded(genres)),
            foldersState = MutableStateFlow(CollectionUiState.Loaded(folders)),
            onTrackClick = {},
            header = { Text("Library", Modifier.padding(16.dp)) },
            mostPlayed = listOf(tracks[3], tracks[0], tracks[4], tracks[2], tracks[1]),
            onThisDay = listOf(tracks[1], tracks[4], tracks[0]),
            today = java.time.LocalDate.of(2026, 11, 29),
        )
    }
}
