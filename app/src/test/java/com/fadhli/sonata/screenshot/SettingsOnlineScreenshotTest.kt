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
import com.fadhli.sonata.ui.settings.ClearOnlineDataSurface
import com.fadhli.sonata.ui.settings.OnlineExplainerSurface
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
 * The Online sources section of Settings (i116-b) at the phone width the other Settings captures use (390dp), with the
 * switch off and on, and the two Online dialogs: the one-time explainer and the "Clear online data" confirmation. The
 * canvas is taller than a phone so the whole Online section (after Data) is inside the captured viewport. The dialogs
 * are drawn as their surfaces, not their [androidx.compose.ui.window.Dialog] windows (see `ConfirmationDialogSurface`).
 * Same capture rules as [ScreenshotTest]: paused clock, one settled frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1000dp-xhdpi", application = android.app.Application::class)
class SettingsOnlineScreenshotTest {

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

    /** The whole Settings screen with the Online section, the switch as given. */
    private fun settingsOnline(online: Boolean, wifiOnly: Boolean): @Composable () -> Unit = {
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
                    onlineSourcesEnabled = online,
                    onlineWifiOnly = wifiOnly,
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
    fun settings_screen_online_off() = shoot("settings_screen_online_off") {
        // The default on a fresh install: the switch off, Wi-Fi only greyed out.
        settingsOnline(online = false, wifiOnly = true)()
    }

    @Test
    fun settings_screen_online_on() = shoot("settings_screen_online_on") {
        settingsOnline(online = true, wifiOnly = true)()
    }

    @Test
    fun settings_online_explainer() = shoot("settings_online_explainer") {
        OnlineExplainerSurface(onTurnOn = {}, onCancel = {})
    }

    @Test
    fun settings_online_clearDialog() = shoot("settings_online_clear_dialog") {
        ClearOnlineDataSurface(onConfirm = {}, onCancel = {})
    }
}
