package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.ui.navigation.ROUTE_SETTINGS
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.settings.AppVersion
import com.fadhli.sonata.ui.settings.SettingsScreen
import com.fadhli.sonata.ui.settings.SettingsUiState
import com.fadhli.sonata.ui.settings.buildSettingsSections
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
 * The Settings Audio section at 360dp, the narrowest phone width, where the "play on headphones" row (i51-b) has the
 * least room beside its title and secondary line, and at font scale 1.3 where the title and the trailing "off" are
 * widest. The 390dp baselines in [ScreenshotTest] do not cover either case. Same capture rules as
 * [ScreenshotTest]: paused clock, one settled frame, same threshold. The height is tall enough that the Audio section
 * (the last section that matters here) is inside the captured viewport at 1.3x. It is taller than 1000dp since i116-b:
 * the Online section now sits between Data and Audio and pushed the Audio rows below the old 1000dp viewport.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xhdpi", application = android.app.Application::class)
class SettingsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    private fun shoot(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SonataTheme {
                    Box(Modifier.fillMaxSize().background(SonataPaper)) { content() }
                }
            }
        }
        // Fixed virtual time so the screen settles on one frame, as in ScreenshotTest.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private fun settingsAudio(headsetAutoPlay: Boolean): @Composable () -> Unit = {
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
                    equalizerAvailable = true,
                    headsetAutoPlay = headsetAutoPlay,
                ),
            ),
            isRescanning = false,
            onRescan = {},
            onLicensesClick = {},
            header = {
                RouteHeader(
                    route = ROUTE_SETTINGS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                )
            },
        )
    }

    @Test
    fun settings_screen_audio_360() = shoot("settings_screen_audio_360") {
        settingsAudio(headsetAutoPlay = false)()
    }

    @Test
    // i49-b: Audio section with the volume normalization row at 1.3x. Supersedes the old 390dp case, which the
    // Online section (i116-b) pushed below its viewport; 360dp is the narrower, worse case.
    fun settings_screen_audio_360_fontScale1_3() = shoot("settings_screen_audio_360_font1_3", fontScale = 1.3f) {
        // Off, the wider of the two trailing values ("off" is longer than "on"), so this is the tight case.
        settingsAudio(headsetAutoPlay = false)()
    }

    // i51-b: the "play on headphones" row switched on (moved here from the 390dp class: the Data section pushed it off-screen there).
    @Test
    fun settings_screen_headsetOn_360() = shoot("settings_screen_headset_on_360") {
        settingsAudio(headsetAutoPlay = true)()
    }
}
