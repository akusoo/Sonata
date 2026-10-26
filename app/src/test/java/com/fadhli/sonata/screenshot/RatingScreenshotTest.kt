package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.data.library.TrackDetails
import com.fadhli.sonata.screenshot.ScreenshotFixtures.tracks
import com.fadhli.sonata.ui.sheets.TrackInfoSheet
import com.fadhli.sonata.ui.sheets.TrackOverflowSheet
import com.fadhli.sonata.ui.theme.SonataPaper
import com.fadhli.sonata.ui.theme.SonataTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The rating row (i66-a) at the narrowest phone width, 360dp, where the `rating` label has the least room beside the
 * five 48dp stars, and at font scale 1.3 where the label is widest. The 390dp baselines in [ScreenshotTest] do not
 * cover either case. Same capture rules as [ScreenshotTest]: paused clock, one settled frame, same threshold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class RatingScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    private fun shoot(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        // A ModalBottomSheet lays out in a Popup whose density comes from the activity's configuration, not from
        // the LocalDensity override below, so the sheet ignores the override. Set the configuration too.
        val resources = composeRule.activity.resources
        resources.configuration.fontScale = fontScale
        resources.updateConfiguration(resources.configuration, resources.displayMetrics)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SonataTheme {
                    Box(Modifier.fillMaxSize().background(SonataPaper)) { content() }
                }
            }
        }
        // Fixed virtual time so the sheet slide-in has landed, as in ScreenshotTest.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private fun trackOverflowRated3(): @Composable () -> Unit = {
        TrackOverflowSheet(
            track = tracks.first(),
            isFavorite = true,
            rating = 3,
            onRate = {},
            onPlayNext = {},
            onAddToQueue = {},
            onAddToPlaylist = {},
            onToggleFavorite = {},
            onGoToAlbum = {},
            onGoToArtist = {},
            onTrackInfo = {},
            onDismiss = {},
        )
    }

    private fun trackInfoRated4(): @Composable () -> Unit = {
        TrackInfoSheet(
            details = TrackDetails(
                trackId = 1L,
                mimeType = "audio/flac",
                bitrateBps = null,
                sampleRateHz = 44_100,
                sizeBytes = 31_457_280L,
                dateAddedSeconds = 1_234_567_891L,
                path = "/storage/emulated/0/Music/Artist Name/Song Title One.flac",
            ),
            rating = 4,
            onRate = {},
            onDismiss = {},
        )
    }

    @Test
    fun sheet_trackOverflow_rated3_360() = shoot("sheet_track_overflow_rated3_360", content = trackOverflowRated3())

    @Test
    fun sheet_trackOverflow_rated3_360_fontScale1_3() = shoot(
        "sheet_track_overflow_rated3_360_font1_3",
        fontScale = 1.3f,
        content = trackOverflowRated3(),
    )

    @Test
    fun sheet_trackInfo_rated_360() = shoot("sheet_track_info_rated_360", content = trackInfoRated4())

    @Test
    fun sheet_trackInfo_rated_360_fontScale1_3() = shoot(
        "sheet_track_info_rated_360_font1_3",
        fontScale = 1.3f,
        content = trackInfoRated4(),
    )
}
