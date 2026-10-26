package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.screenshot.ScreenshotFixtures.tracks
import com.fadhli.sonata.ui.navigation.ROUTE_PLAYLISTS
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.playlist.M3uConflictDialog
import com.fadhli.sonata.ui.playlist.M3uNoSongsDialog
import com.fadhli.sonata.ui.playlist.M3uPreviewSurface
import com.fadhli.sonata.ui.playlist.PlaylistsScreen
import com.fadhli.sonata.ui.playlist.PlaylistsUiState
import com.fadhli.sonata.ui.sheets.PlaylistOverflowSheet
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

/** Shared by both M3U screenshot classes: the same comparison threshold as [ScreenshotTest]. */
private val m3uOptions = RoborazziOptions(
    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
)

/**
 * Captures [content] on the paper background at its settled state. The clock auto-advances here, not paused as in
 * [ScreenshotTest]: the import text field starts a label animation on its first composition, and a frozen clock
 * never lets that finish (Compose then never reports idle). Every M3U screen is finite, so auto-advance settles.
 * [settle] runs once the first frame is up (to press a toggle, say); the capture is taken after everything it
 * started has finished.
 */
private fun ComposeContentTestRule.captureM3u(
    name: String,
    fontScale: Float = 1f,
    settle: ComposeContentTestRule.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    mainClock.autoAdvance = true
    setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            SonataTheme {
                Box(Modifier.fillMaxSize().background(SonataPaper)) { content() }
            }
        }
    }
    waitForIdle()
    settle()
    waitForIdle()
    captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = m3uOptions)
}

private val samplePlaylists = listOf(
    PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 1234567890L),
    PlaylistEntity(id = 2L, name = "Sunday Reset", createdAt = 1234567900L),
    PlaylistEntity(id = 3L, name = "Focus Sessions", createdAt = 1234567910L, pinnedAt = 1234568000L),
)

/** Lines the way a file manager's .m3u names them: long absolute paths whose file names sit at the end. */
private fun notFoundLines(count: Int): List<String> = (1..count).map { n ->
    if (n == 4) {
        "http://radio.example.net/stream/evening-mix-$n.mp3"
    } else {
        "/storage/emulated/0/Music/Old Rips/Disc %02d/Track %02d - A Somewhat Long Title Here.mp3".format(n, n)
    }
}

/**
 * The sheet and the import dialogs at the phone size the other screenshots use (390dp). The preview is drawn as its
 * surface, not its [androidx.compose.ui.window.Dialog]: a text field in a dialog window never idles under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class M3uDialogScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sheet_playlistOverflow_withExportRow() = composeRule.captureM3u("m3u_sheet_playlist_overflow") {
        PlaylistOverflowSheet(
            playlist = samplePlaylists[0],
            tracks = tracks.take(3),
            onPlay = {},
            onShuffle = {},
            onRename = {},
            onTogglePin = {},
            onExport = {},
            onDelete = {},
            onDismiss = {},
        )
    }

    @Test
    fun preview_someNotFound_collapsed() = composeRule.captureM3u("m3u_preview_not_found_collapsed") {
        M3uPreviewSurface(
            name = "Road Trip",
            onNameChange = {},
            songCount = 14,
            notFoundCount = 3,
            notFoundShown = notFoundLines(3),
            notFoundMore = 0,
            onImport = {},
            onCancel = {},
        )
    }

    @Test
    fun preview_someNotFound_listExpanded() = composeRule.captureM3u(
        name = "m3u_preview_not_found_expanded",
        settle = {
            onNodeWithContentDescription("Show the songs not found").performClick()
        },
    ) {
        // 27 not found: the first 20 are listed in a short scrolling list, then "+7 more".
        M3uPreviewSurface(
            name = "Road Trip",
            onNameChange = {},
            songCount = 14,
            notFoundCount = 27,
            notFoundShown = notFoundLines(20),
            notFoundMore = 7,
            onImport = {},
            onCancel = {},
        )
    }

    @Test
    fun preview_allFound_noToggle() = composeRule.captureM3u("m3u_preview_all_found") {
        M3uPreviewSurface(
            name = "Road Trip",
            onNameChange = {},
            songCount = 14,
            notFoundCount = 0,
            notFoundShown = emptyList(),
            notFoundMore = 0,
            onImport = {},
            onCancel = {},
        )
    }

    @Test
    fun noSongs_closeOnly() = composeRule.captureM3u("m3u_no_songs") {
        M3uNoSongsDialog(onClose = {})
    }

    @Test
    fun conflict_replaceKeepBothCancel() = composeRule.captureM3u("m3u_conflict") {
        M3uConflictDialog(
            name = "Late Shift",
            onReplace = {},
            onKeepBoth = {},
            onCancel = {},
        )
    }
}

/** The Lists screen at 360dp, the narrowest phone the link strip has to fit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class M3uListsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun listsScreen(state: PlaylistsUiState): @Composable () -> Unit = {
        PlaylistsScreen(
            state = state,
            onPlaylistClick = {},
            onCreateConfirm = {},
            onRenameConfirm = { _, _ -> },
            onDeleteConfirm = {},
            onPinClick = {},
            onUnpinClick = {},
            onImportClick = {},
            header = {
                RouteHeader(
                    route = ROUTE_PLAYLISTS,
                    onTabClick = {},
                    onSearchClick = {},
                    onBackClick = {},
                    onSettingsClick = {},
                )
            },
        )
    }

    @Test
    fun lists_bothLinks_360() = composeRule.captureM3u(
        name = "m3u_lists_both_links_360",
        content = listsScreen(PlaylistsUiState.Loaded(samplePlaylists)),
    )

    @Test
    fun lists_bothLinks_360_fontScale1_3() = composeRule.captureM3u(
        name = "m3u_lists_both_links_360_font1_3",
        fontScale = 1.3f,
        content = listsScreen(PlaylistsUiState.Loaded(samplePlaylists)),
    )

    @Test
    fun lists_emptyState_importLinkOnly_360() = composeRule.captureM3u(
        name = "m3u_lists_empty_import_only_360",
        content = listsScreen(PlaylistsUiState.Loaded(emptyList())),
    )

    @Test
    fun conflict_360() = composeRule.captureM3u("m3u_conflict_360") {
        M3uConflictDialog(
            name = "Late Shift",
            onReplace = {},
            onKeepBoth = {},
            onCancel = {},
        )
    }
}
