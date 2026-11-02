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
import com.fadhli.sonata.data.backup.BackupCount
import com.fadhli.sonata.data.backup.BackupData
import com.fadhli.sonata.data.backup.BackupPreview
import com.fadhli.sonata.data.backup.BackupSettings
import com.fadhli.sonata.ui.navigation.ROUTE_SETTINGS
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.settings.AppVersion
import com.fadhli.sonata.ui.settings.BackupPreviewSurface
import com.fadhli.sonata.ui.settings.BackupReplaceSurface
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
 * The backup rows (i99) and the restore dialogs at the phone width the other Settings captures use (390dp). The
 * dialogs are drawn as their surfaces, not their [androidx.compose.ui.window.Dialog] windows (see
 * `ConfirmationDialogSurface`). Same capture rules as [ScreenshotTest]: paused clock, one settled frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class BackupScreenshotTest {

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
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    /** A preview of a backup file; [matched]/[notFound] are per kind, and playlist songs share the playlist counts. */
    private fun preview(
        favorites: BackupCount = BackupCount(matched = 12, notFound = 0),
        playlistCount: Int = 2,
        playlistTracks: BackupCount = BackupCount(matched = 18, notFound = 0),
        ratings: BackupCount = BackupCount(matched = 9, notFound = 0),
        playCounts: BackupCount = BackupCount(matched = 30, notFound = 0),
        listens: BackupCount = BackupCount(matched = 240, notFound = 0),
        hasSettings: Boolean = true,
    ) = BackupPreview(
        data = BackupData(
            createdAt = 1_767_000_000_000L,
            appVersionCode = 131,
            tracks = emptyList(),
            favorites = emptyList(),
            playlists = emptyList(),
            ratings = emptyList(),
            playCounts = emptyList(),
            listens = emptyList(),
            settings = BackupSettings(
                sortOrder = null,
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = emptyList(),
            ),
        ),
        resolved = emptyMap(),
        tracks = BackupCount(matched = 0, notFound = 0),
        favorites = favorites,
        playlistCount = playlistCount,
        playlistTracks = playlistTracks,
        ratings = ratings,
        playCounts = playCounts,
        listens = listens,
        hasSettings = hasSettings,
    )

    @Test
    fun settings_screen_withDataSection() = shoot("backup_settings_data_390") {
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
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
    fun preview_someNotFound_withSettings() = shoot("backup_preview_some_not_found") {
        BackupPreviewSurface(
            preview = preview(
                favorites = BackupCount(matched = 12, notFound = 3),
                playlistTracks = BackupCount(matched = 18, notFound = 5),
                ratings = BackupCount(matched = 7, notFound = 2),
                playCounts = BackupCount(matched = 28, notFound = 4),
                listens = BackupCount(matched = 210, notFound = 36),
            ),
            onMerge = {},
            onReplace = {},
            onCancel = {},
        )
    }

    @Test
    fun preview_allFound_noSettings() = shoot("backup_preview_all_found") {
        BackupPreviewSurface(
            preview = preview(hasSettings = false),
            onMerge = {},
            onReplace = {},
            onCancel = {},
        )
    }

    @Test
    fun preview_someNotFound_fontScale1_3() = shoot("backup_preview_some_not_found_font1_3", fontScale = 1.3f) {
        BackupPreviewSurface(
            preview = preview(
                favorites = BackupCount(matched = 12, notFound = 3),
                listens = BackupCount(matched = 210, notFound = 36),
            ),
            onMerge = {},
            onReplace = {},
            onCancel = {},
        )
    }

    @Test
    fun replaceConfirm() = shoot("backup_replace_confirm") {
        BackupReplaceSurface(onConfirm = {}, onCancel = {})
    }
}
