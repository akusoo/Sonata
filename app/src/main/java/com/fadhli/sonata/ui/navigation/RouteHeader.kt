package com.fadhli.sonata.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.BackHeader
import com.fadhli.sonata.ui.common.NavHeader
import com.fadhli.sonata.ui.common.SearchField
import com.fadhli.sonata.ui.theme.SonataTheme

@StringRes
private fun ScreenTitle.stringRes(): Int = when (this) {
    ScreenTitle.LIBRARY -> R.string.header_title_library
    ScreenTitle.PLAYLISTS -> R.string.header_title_playlists
    ScreenTitle.SEARCH -> R.string.header_title_search
    ScreenTitle.QUEUE -> R.string.header_title_queue
    ScreenTitle.SETTINGS -> R.string.header_title_settings
    ScreenTitle.LICENSES -> R.string.header_title_licenses
    ScreenTitle.EXCLUDED_FOLDERS -> R.string.header_title_excluded_folders
    ScreenTitle.STATS -> R.string.header_title_stats
}

/**
 * Renders the header [headerForRoute] picks for [route] (nothing when the route
 * has none). This is the only place that maps the pure header spec to strings
 * and composables; screens receive it as their `header` slot.
 *
 * On Search the corner field is active and shows [searchQuery]; elsewhere it is an
 * idle button that calls [onSearchClick]. [searchQuery] must be synchronous
 * snapshot state, never sourced from a flow (docs/CONVENTIONS.md).
 */
@Composable
fun RouteHeader(
    route: String?,
    onTabClick: (NavTab) -> Unit,
    onSearchClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
) {
    when (val header = headerForRoute(route)) {
        null -> Unit
        is ScreenHeader.Nav -> NavHeader(
            title = stringResource(header.title.stringRes()),
            ghostWord = header.ghostWord,
            activeTab = header.activeTab,
            onTabClick = onTabClick,
            onSettingsClick = if (showsSettingsLink(route)) onSettingsClick else null,
            searchField = {
                SearchField(
                    query = searchQuery,
                    active = route == ROUTE_SEARCH,
                    onQueryChange = onSearchQueryChange,
                    onClick = onSearchClick,
                )
            },
            modifier = modifier,
        )
        is ScreenHeader.Back -> BackHeader(
            label = stringResource(
                when (header.target) {
                    BackTarget.NOW_PLAYING -> R.string.back_link_now_playing
                    BackTarget.LISTS -> R.string.back_link_lists
                    BackTarget.LIBRARY -> R.string.back_link_library
                    BackTarget.SEARCH -> R.string.back_link_search
                    BackTarget.BACK -> R.string.back_link_back
                    BackTarget.SETTINGS -> R.string.back_link_settings
                    BackTarget.LICENSES -> R.string.back_link_licenses
                },
            ),
            contentDescription = stringResource(
                when (header.target) {
                    BackTarget.NOW_PLAYING -> R.string.nav_back_to_now_playing_content_description
                    BackTarget.LISTS -> R.string.nav_back_to_playlists_content_description
                    BackTarget.LIBRARY -> R.string.nav_back_to_library_content_description
                    BackTarget.SEARCH -> R.string.nav_back_to_search_content_description
                    BackTarget.BACK -> R.string.nav_back_content_description
                    BackTarget.SETTINGS -> R.string.nav_back_to_settings_content_description
                    BackTarget.LICENSES -> R.string.nav_back_to_licenses_content_description
                },
            ),
            onBackClick = onBackClick,
            ghostWord = header.ghostWord,
            title = header.title?.let { stringResource(it.stringRes()) },
            modifier = modifier,
        )
    }
}

// Previews

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun RouteHeaderLibraryPreview() {
    SonataTheme { RouteHeader(ROUTE_LIBRARY, onTabClick = {}, onSearchClick = {}, onBackClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun RouteHeaderSearchPreview() {
    SonataTheme {
        RouteHeader(ROUTE_SEARCH, onTabClick = {}, onSearchClick = {}, onBackClick = {}, searchQuery = "vane")
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun RouteHeaderQueuePreview() {
    SonataTheme { RouteHeader(ROUTE_QUEUE, onTabClick = {}, onSearchClick = {}, onBackClick = {}) }
}
