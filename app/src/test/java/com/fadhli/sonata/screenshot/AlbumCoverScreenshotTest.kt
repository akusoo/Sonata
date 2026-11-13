package com.fadhli.sonata.screenshot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.detail.AlbumDetailScreen
import com.fadhli.sonata.ui.detail.AlbumDetailUiState
import com.fadhli.sonata.ui.detail.CoverCandidate
import com.fadhli.sonata.ui.detail.CoverPickerState
import com.fadhli.sonata.ui.sheets.AlbumOverflowSheet
import com.fadhli.sonata.ui.sheets.ChangeCoverSheet
import com.fadhli.sonata.ui.theme.SonataPaper
import com.fadhli.sonata.ui.theme.SonataTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.ByteArrayOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The album cover actions (i116-c) at the phone size the other captures use (390dp): the album detail with the
 * `more` link, the change-cover sheet with eight candidates, its one-line empty state, and the album `more` sheet.
 * The sheets are ModalBottomSheets, so the test runs in an activity (as in [SmartShuffleSheetScreenshotTest]). The
 * candidate covers are real PNG bytes decoded and halftoned by the sheet, as on a device. Same capture rules as
 * [ScreenshotTest]: paused clock, one settled frame, same threshold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class AlbumCoverScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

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
        // Fixed virtual time so the sheet slide-in has landed and the decoded covers are in.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    /** A flat, art-like square cover from [seed]: two colour fields and a disc, deterministic. */
    private fun coverPng(seed: Int): ByteArray {
        val palette = intArrayOf(0xFF2F4858.toInt(), 0xFFD9A441.toInt(), 0xFF8C3B2E.toInt(), 0xFF5B7F5A.toInt(), 0xFF3D3B5C.toInt(), 0xFFE8D8B0.toInt(), 0xFF1F3B3A.toInt(), 0xFFB5523B.toInt())
        val bitmap = Bitmap.createBitmap(500, 500, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(palette[seed % palette.size])
        paint.color = palette[(seed + 3) % palette.size]
        canvas.drawCircle(250f, 250f, 120f + 18f * (seed % 5), paint)
        paint.color = palette[(seed + 5) % palette.size]
        canvas.drawRect(0f, 330f, 500f, 380f, paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private val album = ScreenshotFixtures.albums.first()

    @Test
    fun albumDetail_coverActions() = shoot("album_detail_cover_actions") {
        AlbumDetailScreen(
            state = AlbumDetailUiState.Loaded(
                album = album,
                tracks = ScreenshotFixtures.tracks.take(4),
                favoriteTrackIds = setOf(2L),
                coverActions = true,
            ),
            onPlayAll = {},
            onShuffle = {},
            onTrackClick = {},
            onNotFound = {},
            header = { Text("Album", Modifier.padding(16.dp)) },
        )
    }

    @Test
    fun changeCover_candidates() = shoot("sheet_change_cover_candidates") {
        ChangeCoverSheet(
            picker = CoverPickerState(
                candidates = (1..8).map { CoverCandidate("r$it", coverPng(it)) },
                loading = false,
            ),
            onPick = {},
            onDismiss = {},
        )
    }

    @Test
    fun changeCover_emptyLine() = shoot("sheet_change_cover_empty") {
        ChangeCoverSheet(
            picker = CoverPickerState(candidates = emptyList(), loading = false),
            onPick = {},
            onDismiss = {},
        )
    }

    @Test
    fun albumOverflow_coverActions() = shoot("sheet_album_overflow_cover_actions") {
        AlbumOverflowSheet(
            album = album,
            onChangeCover = {},
            onRemoveCover = {},
            onDismiss = {},
        )
    }
}
