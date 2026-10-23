package com.fadhli.sonata

import com.google.common.truth.Truth.assertThat
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.navigation.ROUTE_NOW_PLAYING
import org.junit.Test

/** Covers [shouldShowMiniPlayer]'s visibility decision — see its kdoc. */
class MainActivityKtTest {

    @Test
    fun `hidden before anything has ever played`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "library", hasCurrentTrack = false)).isFalse()
    }

    @Test
    fun `shown on the library route once something is loaded`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "library", hasCurrentTrack = true)).isTrue()
    }

    @Test
    fun `hidden on the Now Playing route even with something loaded`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "nowPlaying", hasCurrentTrack = true)).isFalse()
    }

    @Test
    fun `hidden on the Now Playing route with nothing loaded`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "nowPlaying", hasCurrentTrack = false)).isFalse()
    }

    @Test
    fun `shown when the current route is not yet known, as long as something is loaded`() {
        // navController.currentBackStackEntryAsState() can report null briefly
        // (e.g. before the first destination settles). null is simply not
        // ROUTE_NOW_PLAYING, so this falls back to "show it" rather than
        // needing special-casing — the one route that hides it is opted into
        // explicitly, not the other way around.
        assertThat(shouldShowMiniPlayer(currentRoute = null, hasCurrentTrack = true)).isTrue()
    }

    @Test
    fun `hidden on the Queue route, which is inside the player context`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "queue", hasCurrentTrack = true)).isFalse()
    }

    @Test
    fun `hidden on the Queue route with nothing loaded`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "queue", hasCurrentTrack = false)).isFalse()
    }

    @Test
    fun `still shown on the library and lists routes`() {
        assertThat(shouldShowMiniPlayer(currentRoute = "library", hasCurrentTrack = true)).isTrue()
        assertThat(shouldShowMiniPlayer(currentRoute = "playlists", hasCurrentTrack = true)).isTrue()
    }

    @Test
    fun `now playing bottom padding ignores the mini player so the art size cannot jump`() {
        val withBar = screenBottomPadding(ROUTE_NOW_PLAYING, scaffoldBottom = 120.dp, navigationBarBottom = 24.dp)
        val withoutBar = screenBottomPadding(ROUTE_NOW_PLAYING, scaffoldBottom = 24.dp, navigationBarBottom = 24.dp)
        assertThat(withBar).isEqualTo(withoutBar)
        assertThat(withBar).isEqualTo(24.dp)
    }

    @Test
    fun `other routes keep the scaffold bottom padding`() {
        assertThat(screenBottomPadding("library", scaffoldBottom = 120.dp, navigationBarBottom = 24.dp)).isEqualTo(120.dp)
    }
}
