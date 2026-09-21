package com.fadhli.sonata.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ScreenChromeTest {

    // ====== headerForRoute ======

    @Test
    fun headerForRoute_library() {
        val result = headerForRoute(ROUTE_LIBRARY)
        assertThat(result).isInstanceOf(ScreenHeader.Nav::class.java)
        val nav = result as ScreenHeader.Nav
        assertThat(nav.title).isEqualTo(ScreenTitle.LIBRARY)
        assertThat(nav.ghostWord).isEqualTo("STACK")
        assertThat(nav.activeTab).isEqualTo(NavTab.LIBRARY)
    }

    @Test
    fun headerForRoute_playlists() {
        val result = headerForRoute(ROUTE_PLAYLISTS)
        assertThat(result).isInstanceOf(ScreenHeader.Nav::class.java)
        val nav = result as ScreenHeader.Nav
        assertThat(nav.title).isEqualTo(ScreenTitle.PLAYLISTS)
        assertThat(nav.ghostWord).isEqualTo("LOOSE")
        assertThat(nav.activeTab).isEqualTo(NavTab.LISTS)
    }

    @Test
    fun headerForRoute_search() {
        val result = headerForRoute(ROUTE_SEARCH)
        assertThat(result).isInstanceOf(ScreenHeader.Nav::class.java)
        val nav = result as ScreenHeader.Nav
        assertThat(nav.title).isEqualTo(ScreenTitle.SEARCH)
        assertThat(nav.ghostWord).isEqualTo("FIND")
        assertThat(nav.activeTab).isNull()
    }

    @Test
    fun headerForRoute_queue() {
        val result = headerForRoute(ROUTE_QUEUE)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.NOW_PLAYING)
        assertThat(back.ghostWord).isEqualTo("NEXT")
        assertThat(back.title).isEqualTo(ScreenTitle.QUEUE)
    }

    @Test
    fun headerForRoute_playlistDetail_byId() {
        val result = headerForRoute(playlistDetailRoute(42))
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LISTS)
        assertThat(back.ghostWord).isEqualTo("ORDER")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_playlistDetail_directString() {
        val result = headerForRoute("playlistDetail/7")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LISTS)
        assertThat(back.ghostWord).isEqualTo("ORDER")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_nowPlaying() {
        val result = headerForRoute(ROUTE_NOW_PLAYING)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.BACK)
        assertThat(back.ghostWord).isNull()
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_null() {
        val result = headerForRoute(null)
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_empty() {
        val result = headerForRoute("")
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_unknown() {
        val result = headerForRoute("bogus")
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_nearMissNoSlash() {
        val result = headerForRoute("playlistDetail")
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_playlistsNotDetail() {
        val result = headerForRoute("playlists")
        // "playlists" is ROUTE_PLAYLISTS, not a detail route
        assertThat(result).isInstanceOf(ScreenHeader.Nav::class.java)
        val nav = result as ScreenHeader.Nav
        assertThat(nav.title).isEqualTo(ScreenTitle.PLAYLISTS)
    }

    // ====== activeNavTab ======

    @Test
    fun activeNavTab_library() {
        val result = activeNavTab(ROUTE_LIBRARY)
        assertThat(result).isEqualTo(NavTab.LIBRARY)
    }

    @Test
    fun activeNavTab_playlists() {
        val result = activeNavTab(ROUTE_PLAYLISTS)
        assertThat(result).isEqualTo(NavTab.LISTS)
    }

    @Test
    fun activeNavTab_search() {
        val result = activeNavTab(ROUTE_SEARCH)
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_queue() {
        val result = activeNavTab(ROUTE_QUEUE)
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_nowPlaying() {
        val result = activeNavTab(ROUTE_NOW_PLAYING)
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_playlistDetail() {
        val result = activeNavTab(playlistDetailRoute(42))
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_null() {
        val result = activeNavTab(null)
        assertThat(result).isNull()
    }

    // ====== navTabAction ======

    @Test
    fun navTabAction_libraryFromLibrary() {
        val result = navTabAction(ROUTE_LIBRARY, NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_playlistsFromPlaylists() {
        val result = navTabAction(ROUTE_PLAYLISTS, NavTab.LISTS)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_playlistsFromLibrary() {
        val result = navTabAction(ROUTE_LIBRARY, NavTab.LISTS)
        assertThat(result).isInstanceOf(NavTabAction.NavigateToLists::class.java)
        val nav = result as NavTabAction.NavigateToLists
        assertThat(nav.popUpToLibrary).isFalse()
    }

    @Test
    fun navTabAction_libraryFromPlaylists() {
        val result = navTabAction(ROUTE_PLAYLISTS, NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.PopToLibrary::class.java)
    }

    @Test
    fun navTabAction_libraryFromSearch() {
        val result = navTabAction(ROUTE_SEARCH, NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.PopToLibrary::class.java)
    }

    @Test
    fun navTabAction_playlistsFromSearch() {
        val result = navTabAction(ROUTE_SEARCH, NavTab.LISTS)
        assertThat(result).isInstanceOf(NavTabAction.NavigateToLists::class.java)
        val nav = result as NavTabAction.NavigateToLists
        assertThat(nav.popUpToLibrary).isTrue()
    }

    @Test
    fun navTabAction_nullRoute_library() {
        val result = navTabAction(null, NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_nullRoute_lists() {
        val result = navTabAction(null, NavTab.LISTS)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_unknownRoute_library() {
        val result = navTabAction("bogus", NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_queue_library() {
        val result = navTabAction(ROUTE_QUEUE, NavTab.LIBRARY)
        assertThat(result).isInstanceOf(NavTabAction.None::class.java)
    }

    // ====== searchFieldDisplay ======

    @Test
    fun searchFieldDisplay_inactiveEmpty() {
        val result = searchFieldDisplay("", false)
        assertThat(result.showPlaceholder).isTrue()
        assertThat(result.showClearButton).isFalse()
    }

    @Test
    fun searchFieldDisplay_inactiveWithQuery() {
        val result = searchFieldDisplay("abc", false)
        assertThat(result.showPlaceholder).isTrue()
        assertThat(result.showClearButton).isFalse()
    }

    @Test
    fun searchFieldDisplay_activeEmpty() {
        val result = searchFieldDisplay("", true)
        assertThat(result.showPlaceholder).isTrue()
        assertThat(result.showClearButton).isFalse()
    }

    @Test
    fun searchFieldDisplay_activeWithQuery() {
        val result = searchFieldDisplay("a", true)
        assertThat(result.showPlaceholder).isFalse()
        assertThat(result.showClearButton).isTrue()
    }

    @Test
    fun searchFieldDisplay_activeWithSpace() {
        val result = searchFieldDisplay(" ", true)
        assertThat(result.showPlaceholder).isFalse()
        assertThat(result.showClearButton).isTrue()
    }

    @Test
    fun searchFieldDisplay_activeWithMultipleChars() {
        val result = searchFieldDisplay("hello world", true)
        assertThat(result.showPlaceholder).isFalse()
        assertThat(result.showClearButton).isTrue()
    }
}
