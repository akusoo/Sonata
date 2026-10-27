package com.fadhli.sonata.screenshot

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.sheets.SmartShuffleSheet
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
 * The smart shuffle "how similar" sheet (i67-b) at the narrowest phone width, 360dp, where the helper line wraps the
 * most, and at font scale 1.3 where the helper line and the three levels are widest. The 390dp baseline in
 * [ScreenshotTest] does not cover either case. Same capture rules as [ScreenshotTest]: paused clock, one settled frame,
 * same threshold. The sheet is a ModalBottomSheet, so the font scale is set on the activity's configuration too
 * (see [RatingScreenshotTest]).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class SmartShuffleSheetScreenshotTest {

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

    private fun smartShuffleSheet(): @Composable () -> Unit = {
        // Balanced is the default and the one in effect: its label is the longest of the three words.
        SmartShuffleSheet(selected = SmartShuffleSimilarity.BALANCED, onSelect = {}, onDismiss = {})
    }

    @Test
    fun settings_smartShuffleSheet_360() = shoot("settings_smart_shuffle_sheet_360", content = smartShuffleSheet())

    @Test
    fun settings_smartShuffleSheet_360_fontScale1_3() = shoot(
        "settings_smart_shuffle_sheet_360_font1_3",
        fontScale = 1.3f,
        content = smartShuffleSheet(),
    )
}
