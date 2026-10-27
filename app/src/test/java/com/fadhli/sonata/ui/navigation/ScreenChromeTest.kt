package com.fadhli.sonata.ui.navigation

import com.fadhli.sonata.ui.collection.AutoCollection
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

    // ====== Settings (i15-a) ======

    @Test
    fun headerForRoute_settings() {
        val result = headerForRoute(ROUTE_SETTINGS)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.BACK)
        assertThat(back.ghostWord).isEqualTo("SETUP")
        assertThat(back.title).isEqualTo(ScreenTitle.SETTINGS)
    }

    @Test
    fun activeNavTab_settings() {
        // Settings is not a nav tab: the two-peer nav row (NavTab, navTabAction) is unchanged.
        assertThat(activeNavTab(ROUTE_SETTINGS)).isNull()
    }

    @Test
    fun navTabAction_settingsLibrary() {
        assertThat(navTabAction(ROUTE_SETTINGS, NavTab.LIBRARY)).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun navTabAction_settingsLists() {
        assertThat(navTabAction(ROUTE_SETTINGS, NavTab.LISTS)).isInstanceOf(NavTabAction.None::class.java)
    }

    @Test
    fun headerForRoute_licenses() {
        val result = headerForRoute(ROUTE_LICENSES)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.SETTINGS)
        assertThat(back.ghostWord).isEqualTo("LEGAL")
        assertThat(back.title).isEqualTo(ScreenTitle.LICENSES)
    }

    @Test
    fun headerForRoute_excludedFolders() {
        // i50-b: reached from Settings like Licenses, so its back link goes to Settings.
        val result = headerForRoute(ROUTE_EXCLUDED_FOLDERS)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.SETTINGS)
        assertThat(back.ghostWord).isEqualTo("HIDDEN")
        assertThat(back.title).isEqualTo(ScreenTitle.EXCLUDED_FOLDERS)
    }

    @Test
    fun headerForRoute_licenseText_byKey() {
        val result = headerForRoute(licenseTextRoute("apache_2_0"))
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LICENSES)
        assertThat(back.ghostWord).isNull()
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_licenseText_emptyKeyIsNull() {
        assertThat(headerForRoute("licenseText/")).isNull()
    }

    @Test
    fun showsSettingsLink_onLibraryAndListsOnly() {
        assertThat(showsSettingsLink(ROUTE_LIBRARY)).isTrue()
        assertThat(showsSettingsLink(ROUTE_PLAYLISTS)).isTrue()
        assertThat(showsSettingsLink(ROUTE_SEARCH)).isFalse()
        assertThat(showsSettingsLink(ROUTE_SETTINGS)).isFalse()
        assertThat(showsSettingsLink(null)).isFalse()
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

    // ====== Album Detail Route ======

    @Test
    fun albumDetailRoute_buildsCorrectly() {
        val result = albumDetailRoute(42)
        assertThat(result).isEqualTo("albumDetail/42")
    }

    @Test
    fun albumDetailRoute_withZeroId() {
        val result = albumDetailRoute(0)
        assertThat(result).isEqualTo("albumDetail/0")
    }

    @Test
    fun albumDetailRoute_withLargeId() {
        val result = albumDetailRoute(999_999_999)
        assertThat(result).isEqualTo("albumDetail/999999999")
    }

    @Test
    fun headerForRoute_albumDetail() {
        val result = headerForRoute("albumDetail/42")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("PRESS")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_albumDetail_directString() {
        val result = headerForRoute("albumDetail/7")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("PRESS")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_albumDetail_empty() {
        val result = headerForRoute("albumDetail/")
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_albumDetail_nearMiss() {
        val result = headerForRoute("albumDetailX/1")
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_albumDetail() {
        val result = activeNavTab("albumDetail/42")
        assertThat(result).isNull()
    }

    // ====== Artist Detail Route ======

    @Test
    fun artistDetailRoute_buildsCorrectly() {
        val result = artistDetailRoute(7)
        assertThat(result).isEqualTo("artistDetail/7")
    }

    @Test
    fun artistDetailRoute_withZeroId() {
        val result = artistDetailRoute(0)
        assertThat(result).isEqualTo("artistDetail/0")
    }

    @Test
    fun artistDetailRoute_withLargeId() {
        val result = artistDetailRoute(999_999_999)
        assertThat(result).isEqualTo("artistDetail/999999999")
    }

    @Test
    fun headerForRoute_artistDetail() {
        val result = headerForRoute("artistDetail/7")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.SEARCH)
        assertThat(back.ghostWord).isEqualTo("NAMES")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_artistDetail_directString() {
        val result = headerForRoute("artistDetail/42")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.SEARCH)
        assertThat(back.ghostWord).isEqualTo("NAMES")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_artistDetail_empty() {
        val result = headerForRoute("artistDetail/")
        assertThat(result).isNull()
    }

    @Test
    fun headerForRoute_artistDetail_nearMiss() {
        val result = headerForRoute("artistDetailX/1")
        assertThat(result).isNull()
    }

    @Test
    fun activeNavTab_artistDetail() {
        val result = activeNavTab("artistDetail/7")
        assertThat(result).isNull()
    }

    // ====== Genre Detail Route (i54-a) ======

    @Test
    fun genreDetailRoute_buildsCorrectly() {
        assertThat(genreDetailRoute(42)).isEqualTo("genreDetail/42")
    }

    @Test
    fun genreDetailRoute_withZeroId() {
        // 0 is NO_GENRE_ID, the "No genre" entry, so its route must be built like any other id.
        assertThat(genreDetailRoute(0)).isEqualTo("genreDetail/0")
    }

    @Test
    fun headerForRoute_genreDetail() {
        val result = headerForRoute(genreDetailRoute(42))
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("GENRE")
        // The genre name is the screen's own title (a ScreenTitle is a fixed enum), as on album and artist detail.
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_genreDetail_directString() {
        val result = headerForRoute("genreDetail/7")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("GENRE")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_genreDetail_empty() {
        assertThat(headerForRoute("genreDetail/")).isNull()
    }

    @Test
    fun headerForRoute_genreDetail_nearMiss() {
        assertThat(headerForRoute("genreDetailX/1")).isNull()
    }

    @Test
    fun activeNavTab_genreDetail() {
        assertThat(activeNavTab(genreDetailRoute(42))).isNull()
    }

    // ====== Folder Detail Route (i54-b) ======

    @Test
    fun folderDetailRoute_buildsCorrectly() {
        assertThat(folderDetailRoute(42)).isEqualTo("folderDetail/42")
    }

    @Test
    fun headerForRoute_folderDetail() {
        // Literal route, so this fails on the header assertion (not on the route builder stub).
        val result = headerForRoute("folderDetail/42")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("FOLDER")
        // The folder name and full path are drawn by the screen body (ScreenTitle is a fixed enum), as on genre detail.
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_folderDetail_directString() {
        val result = headerForRoute("folderDetail/7")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LIBRARY)
        assertThat(back.ghostWord).isEqualTo("FOLDER")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_folderDetail_empty() {
        assertThat(headerForRoute("folderDetail/")).isNull()
    }

    @Test
    fun headerForRoute_folderDetail_nearMiss() {
        assertThat(headerForRoute("folderDetailX/1")).isNull()
    }

    @Test
    fun activeNavTab_folderDetail() {
        assertThat(activeNavTab("folderDetail/7")).isNull()
    }

    // ====== Stats edition page (i59-b) ======

    @Test
    fun headerForRoute_stats() {
        // Reached from Settings > Library (the listening history row), so its back link goes to Settings, like Licenses.
        // The ghost word is "EDITION" and the title is "stats" (lowercase, as the page copy is).
        val result = headerForRoute(ROUTE_STATS)
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.SETTINGS)
        assertThat(back.ghostWord).isEqualTo("EDITION")
        assertThat(back.title).isEqualTo(ScreenTitle.STATS)
    }

    // ====== Auto collection route (i53-a) ======

    @Test
    fun autoCollectionRoute_buildsCorrectly() {
        assertThat(autoCollectionRoute(AutoCollection.RECENTLY_ADDED)).isEqualTo("autoCollection/recentlyAdded")
        assertThat(autoCollectionRoute(AutoCollection.MOST_PLAYED)).isEqualTo("autoCollection/mostPlayed")
    }

    @Test
    fun headerForRoute_autoCollection() {
        // Literal route, so this fails on the header assertion (not on the route builder stub).
        // Reached from the Lists screen's "auto" section, so the back link goes to Lists, like playlist detail.
        // The collection name is drawn by the screen body (ScreenTitle is a fixed enum), as on folder detail.
        val result = headerForRoute("autoCollection/recentlyAdded")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LISTS)
        assertThat(back.ghostWord).isEqualTo("AUTO")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_autoCollection_mostPlayed() {
        val result = headerForRoute("autoCollection/mostPlayed")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LISTS)
        assertThat(back.ghostWord).isEqualTo("AUTO")
        assertThat(back.title).isNull()
    }

    @Test
    fun headerForRoute_autoCollection_empty() {
        assertThat(headerForRoute("autoCollection/")).isNull()
    }

    @Test
    fun headerForRoute_autoCollection_nearMiss() {
        assertThat(headerForRoute("autoCollectionX/mostPlayed")).isNull()
    }

    @Test
    fun activeNavTab_autoCollection() {
        assertThat(activeNavTab("autoCollection/mostPlayed")).isNull()
    }

    // Never played (i53-b): the route is the same autoCollection/{kind} pattern, so it gets the same back header.

    @Test
    fun autoCollectionRoute_neverPlayed() {
        assertThat(autoCollectionRoute(AutoCollection.NEVER_PLAYED)).isEqualTo("autoCollection/neverPlayed")
    }

    @Test
    fun headerForRoute_autoCollection_neverPlayed() {
        val result = headerForRoute("autoCollection/neverPlayed")
        assertThat(result).isInstanceOf(ScreenHeader.Back::class.java)
        val back = result as ScreenHeader.Back
        assertThat(back.target).isEqualTo(BackTarget.LISTS)
        assertThat(back.ghostWord).isEqualTo("AUTO")
        assertThat(back.title).isNull()
    }
}
