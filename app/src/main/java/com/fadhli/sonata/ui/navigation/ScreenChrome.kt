package com.fadhli.sonata.ui.navigation

/** The two lateral peers in the nav row. Search is neither. */
enum class NavTab { LIBRARY, LISTS }

/** Big Archivo title of a header; the composable maps it to a string and appends the period. */
enum class ScreenTitle { LIBRARY, PLAYLISTS, SEARCH, QUEUE, SETTINGS, LICENSES, EXCLUDED_FOLDERS, STATS }

/** Where a back link goes; the composable maps it to the link label and TalkBack label. */
enum class BackTarget { NOW_PLAYING, LISTS, LIBRARY, SEARCH, BACK, SETTINGS, LICENSES }

/** Which header a route gets, and its ghost word / title / back label. */
sealed interface ScreenHeader {
    /** Library, Lists, Search: title, nav row, corner Search Field. [activeTab] is null on Search. */
    data class Nav(
        val title: ScreenTitle,
        val ghostWord: String,
        val activeTab: NavTab?,
    ) : ScreenHeader

    /** Queue, Playlist detail, Now Playing: back link, optional ghost word and title. */
    data class Back(
        val target: BackTarget,
        val ghostWord: String?,
        val title: ScreenTitle?,
    ) : ScreenHeader
}

/** The header for [route], or null for a route with none (unknown, or null while the first destination settles). */
fun headerForRoute(route: String?): ScreenHeader? = when {
    route == ROUTE_LIBRARY -> ScreenHeader.Nav(ScreenTitle.LIBRARY, "STACK", NavTab.LIBRARY)
    route == ROUTE_PLAYLISTS -> ScreenHeader.Nav(ScreenTitle.PLAYLISTS, "LOOSE", NavTab.LISTS)
    route == ROUTE_SEARCH -> ScreenHeader.Nav(ScreenTitle.SEARCH, "FIND", activeTab = null)
    route == ROUTE_QUEUE -> ScreenHeader.Back(BackTarget.NOW_PLAYING, "NEXT", ScreenTitle.QUEUE)
    route == ROUTE_SETTINGS -> ScreenHeader.Back(BackTarget.BACK, "SETUP", ScreenTitle.SETTINGS)
    route == ROUTE_LICENSES -> ScreenHeader.Back(BackTarget.SETTINGS, "LEGAL", ScreenTitle.LICENSES)
    route == ROUTE_STATS -> ScreenHeader.Back(BackTarget.SETTINGS, "EDITION", ScreenTitle.STATS)
    route == ROUTE_EXCLUDED_FOLDERS -> ScreenHeader.Back(BackTarget.SETTINGS, "HIDDEN", ScreenTitle.EXCLUDED_FOLDERS)
    route != null && route.startsWith(ROUTE_LICENSE_TEXT_PREFIX) &&
        route.length > ROUTE_LICENSE_TEXT_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LICENSES, ghostWord = null, title = null)
    route == ROUTE_NOW_PLAYING -> ScreenHeader.Back(BackTarget.BACK, ghostWord = null, title = null)
    route != null && route.startsWith(ROUTE_PLAYLIST_DETAIL_PREFIX) &&
        route.length > ROUTE_PLAYLIST_DETAIL_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LISTS, "ORDER", title = null)
    route != null && route.startsWith(ROUTE_ALBUM_DETAIL_PREFIX) &&
        route.length > ROUTE_ALBUM_DETAIL_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LIBRARY, "PRESS", title = null)
    route != null && route.startsWith(ROUTE_ARTIST_DETAIL_PREFIX) &&
        route.length > ROUTE_ARTIST_DETAIL_PREFIX.length ->
        ScreenHeader.Back(BackTarget.SEARCH, "NAMES", title = null)
    route != null && route.startsWith(ROUTE_GENRE_DETAIL_PREFIX) &&
        route.length > ROUTE_GENRE_DETAIL_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LIBRARY, "GENRE", title = null)
    route != null && route.startsWith(ROUTE_FOLDER_DETAIL_PREFIX) &&
        route.length > ROUTE_FOLDER_DETAIL_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LIBRARY, "FOLDER", title = null)
    // Auto collections (i53-a) are reached from the Lists screen's "auto" section, so the back link goes there.
    route != null && route.startsWith(ROUTE_AUTO_COLLECTION_PREFIX) &&
        route.length > ROUTE_AUTO_COLLECTION_PREFIX.length ->
        ScreenHeader.Back(BackTarget.LISTS, "AUTO", title = null)
    else -> null
}

/**
 * Whether the header of [route] shows the "settings" link (i15-a): the two lateral peers only. Search is a
 * transient view and does not get one.
 */
fun showsSettingsLink(route: String?): Boolean = route == ROUTE_LIBRARY || route == ROUTE_PLAYLISTS

/** Which nav tab is active on [route]: Library route is LIBRARY, playlists route is LISTS, anything else null. */
fun activeNavTab(route: String?): NavTab? = (headerForRoute(route) as? ScreenHeader.Nav)?.activeTab

/** What tapping a nav-row link does. Library and Lists are lateral peers: the back stack must never grow. */
sealed interface NavTabAction {
    /** Already on that tab. */
    data object None : NavTabAction

    /** `popBackStack(ROUTE_LIBRARY, inclusive = false)`. */
    data object PopToLibrary : NavTabAction

    /** `navigate(ROUTE_PLAYLISTS) { launchSingleTop = true }`, plus `popUpTo(ROUTE_LIBRARY)` (non-inclusive) when [popUpToLibrary]. */
    data class NavigateToLists(val popUpToLibrary: Boolean) : NavTabAction
}

/** Decides what tapping [target] in the nav row does when the current route is [currentRoute]. */
fun navTabAction(currentRoute: String?, target: NavTab): NavTabAction = when (currentRoute) {
    ROUTE_LIBRARY -> when (target) {
        NavTab.LIBRARY -> NavTabAction.None
        NavTab.LISTS -> NavTabAction.NavigateToLists(popUpToLibrary = false)
    }
    ROUTE_PLAYLISTS -> when (target) {
        NavTab.LIBRARY -> NavTabAction.PopToLibrary
        NavTab.LISTS -> NavTabAction.None
    }
    ROUTE_SEARCH -> when (target) {
        NavTab.LIBRARY -> NavTabAction.PopToLibrary
        NavTab.LISTS -> NavTabAction.NavigateToLists(popUpToLibrary = true)
    }
    // The nav row only exists on the three routes above.
    else -> NavTabAction.None
}

/** What the Search Field draws. */
data class SearchFieldDisplay(val showPlaceholder: Boolean, val showClearButton: Boolean)

/**
 * Placeholder and clear-button visibility. [active] is true on the Search screen (real query shown,
 * clear button possible), false on Library/Lists (always the placeholder, never a clear button).
 */
fun searchFieldDisplay(query: String, active: Boolean): SearchFieldDisplay {
    val hasQuery = active && query.isNotEmpty()
    return SearchFieldDisplay(showPlaceholder = !hasQuery, showClearButton = hasQuery)
}
