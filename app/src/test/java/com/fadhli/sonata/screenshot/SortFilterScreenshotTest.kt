package com.fadhli.sonata.screenshot

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.library.LibraryFilterLine
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortOrder
import com.fadhli.sonata.ui.sheets.SortFilterSheet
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
 * The Sort & Filter sheet's rating sort and minimum-rating row (i66-b) at 360dp, the narrowest phone width,
 * where the six minimum-rating choices have the least room, and at font scale 1.3 where the labels are widest.
 * The entry line with every filter on (rating sort, minimum rating, favorites only) is the crowded case for the
 * Tracks tab's line. Same capture rules as [ScreenshotTest]: paused clock, one settled frame, same threshold.
 * The 390dp sheet is in [ScreenshotTest].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = Application::class)
class SortFilterScreenshotTest {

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

    private fun sheetRatingMin3(): @Composable () -> Unit = {
        SortFilterSheet(
            sortOrder = SortOrder.RATING,
            direction = SortDirection.DEFAULT,
            favoritesOnly = false,
            minRating = 3,
            onApply = { _, _, _, _ -> },
            onDismiss = {},
            onRescan = {},
        )
    }

    @Test
    fun sheet_sortFilter_ratingMin3_360() = shoot("sheet_sort_filter_rating_min3_360", content = sheetRatingMin3())

    @Test
    fun sheet_sortFilter_ratingMin3_360_fontScale1_3() = shoot(
        "sheet_sort_filter_rating_min3_360_font1_3",
        fontScale = 1.3f,
        content = sheetRatingMin3(),
    )

    @Test
    fun libraryFilterLine_ratingMin3Favorites_360() = shoot("library_filter_line_rating_min3_favorites_360") {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            LibraryFilterLine(
                sortOrder = SortOrder.RATING,
                sortDirection = SortDirection.DEFAULT,
                favoritesOnly = true,
                onOpenSort = {},
                onFavoritesOnlyChange = {},
                minRating = 3,
            )
        }
    }
}
