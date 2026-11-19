package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.screenshot.ScreenshotFixtures.tracks
import com.fadhli.sonata.ui.collection.AutoCollection
import com.fadhli.sonata.ui.collection.AutoCollectionScreen
import com.fadhli.sonata.ui.collection.AutoCollectionUiState
import com.fadhli.sonata.ui.navigation.ROUTE_PLAYLISTS
import com.fadhli.sonata.ui.navigation.RouteHeader
import com.fadhli.sonata.ui.navigation.autoCollectionRoute
import com.fadhli.sonata.ui.playlist.PlaylistsScreen
import com.fadhli.sonata.ui.playlist.PlaylistsUiState
import com.fadhli.sonata.ui.theme.SonataTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The same comparison threshold as [ScreenshotTest]. */
private val autoOptions = RoborazziOptions(
    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
)

/** Lists rows and collection pages from the auto collections feature (i53-a). Fixture data only. */
private val autoSamplePlaylists = listOf(
    PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 1234567890L),
    PlaylistEntity(id = 2L, name = "Sunday Reset", createdAt = 1234567900L),
    PlaylistEntity(id = 3L, name = "Focus Sessions", createdAt = 1234567910L, pinnedAt = 1234568000L),
)

private val autoCounts = mapOf(
    AutoCollection.RECENTLY_ADDED to 100,
    AutoCollection.NEVER_PLAYED to 37,
    AutoCollection.MOST_PLAYED to 12,
)

/**
 * Captures [content] on the paper background with the clock paused, as [ScreenshotTest] does, so the screen sits on
 * one frame. Phone size 390x844dp unless the class says otherwise.
 */
private fun ComposeContentTestRule.captureAuto(
    name: String,
    fontScale: Float = 1f,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    mainClock.autoAdvance = false
    setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            SonataTheme(darkTheme = darkTheme) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                // The app's Surface supplies the content color; mirror it for dark only so light baselines stay put.
                if (darkTheme) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
                } else {
                    content()
                }
            }
            }
        }
    }
    mainClock.advanceTimeBy(1_000)
    waitForIdle()
    captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = autoOptions)
}

private fun listsScreen(
    state: PlaylistsUiState,
    counts: Map<AutoCollection, Int> = autoCounts,
): @Composable () -> Unit = {
    PlaylistsScreen(
        state = state,
        onPlaylistClick = {},
        onCreateConfirm = {},
        onRenameConfirm = { _, _ -> },
        onDeleteConfirm = {},
        onPinClick = {},
        onUnpinClick = {},
        onImportClick = {},
        autoCounts = counts,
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

private fun collectionPage(
    kind: AutoCollection,
    state: AutoCollectionUiState,
): @Composable () -> Unit = {
    AutoCollectionScreen(
        kind = kind,
        state = state,
        onPlayAll = {},
        onShuffle = {},
        onTrackClick = {},
        onTrackOverflowClick = {},
        header = {
            RouteHeader(
                route = autoCollectionRoute(kind),
                onTabClick = {},
                onSearchClick = {},
                onBackClick = {},
            )
        },
    )
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class AutoCollectionScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lists_autoSection_withPlaylists() = composeRule.captureAuto(
        "lists_auto_section_with_playlists",
        content = listsScreen(PlaylistsUiState.Loaded(autoSamplePlaylists)),
    )

    // i125-b: the Lists page in dark (the Lists board's dark variant).
    @Test
    fun lists_autoSection_withPlaylists_dark() = composeRule.captureAuto(
        "lists_auto_section_with_playlists_dark",
        darkTheme = true,
        content = listsScreen(PlaylistsUiState.Loaded(autoSamplePlaylists)),
    )

    @Test
    fun lists_autoSection_noPlaylists() = composeRule.captureAuto(
        "lists_auto_section_no_playlists",
        content = listsScreen(PlaylistsUiState.Loaded(emptyList())),
    )

    @Test
    fun autoCollection_recentlyAdded_withTracks() = composeRule.captureAuto(
        "auto_collection_recently_added",
        content = collectionPage(
            AutoCollection.RECENTLY_ADDED,
            AutoCollectionUiState.Loaded(tracks = tracks, favoriteTrackIds = setOf(2L)),
        ),
    )

    @Test
    fun autoCollection_mostPlayed_withTracks() = composeRule.captureAuto(
        "auto_collection_most_played",
        content = collectionPage(
            AutoCollection.MOST_PLAYED,
            AutoCollectionUiState.Loaded(tracks = tracks.take(3), favoriteTrackIds = emptySet()),
        ),
    )

    @Test
    fun autoCollection_neverPlayed_withTracks() = composeRule.captureAuto(
        "auto_collection_never_played",
        content = collectionPage(
            AutoCollection.NEVER_PLAYED,
            AutoCollectionUiState.Loaded(tracks = tracks.take(4), favoriteTrackIds = setOf(1L)),
        ),
    )

    @Test
    fun autoCollection_neverPlayed_allCaughtUp() = composeRule.captureAuto(
        "auto_collection_never_played_empty",
        content = collectionPage(
            AutoCollection.NEVER_PLAYED,
            AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
        ),
    )

    @Test
    fun autoCollection_recentlyAdded_empty() = composeRule.captureAuto(
        "auto_collection_recently_added_empty",
        content = collectionPage(
            AutoCollection.RECENTLY_ADDED,
            AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
        ),
    )

    @Test
    fun autoCollection_mostPlayed_empty() = composeRule.captureAuto(
        "auto_collection_most_played_empty",
        content = collectionPage(
            AutoCollection.MOST_PLAYED,
            AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
        ),
    )
}

/** The Lists header rows at the 360dp phone size the other narrow screenshots use. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class AutoCollectionScreenshotTest360 {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lists_autoSection_withPlaylists_360() = composeRule.captureAuto(
        "lists_auto_section_with_playlists_360",
        content = listsScreen(PlaylistsUiState.Loaded(autoSamplePlaylists)),
    )

    @Test
    fun autoCollection_neverPlayed_allCaughtUp_360() = composeRule.captureAuto(
        "auto_collection_never_played_empty_360",
        content = collectionPage(
            AutoCollection.NEVER_PLAYED,
            AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
        ),
    )
}
