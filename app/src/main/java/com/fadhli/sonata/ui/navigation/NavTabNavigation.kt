package com.fadhli.sonata.ui.navigation

import androidx.navigation.NavController

/**
 * Performs the navigation action resulting from tapping a nav tab.
 */
internal fun NavController.performNavTabAction(action: NavTabAction) {
    when (action) {
        NavTabAction.None -> {} // No-op: already on that tab.
        NavTabAction.PopToLibrary -> popBackStack(ROUTE_LIBRARY, inclusive = false)
        is NavTabAction.NavigateToLists -> {
            navigate(ROUTE_PLAYLISTS) {
                launchSingleTop = true
                if (action.popUpToLibrary) {
                    popUpTo(ROUTE_LIBRARY) { inclusive = false }
                }
            }
        }
    }
}

/**
 * Navigate to the search screen.
 */
internal fun NavController.navigateToSearch() {
    navigate(ROUTE_SEARCH) { launchSingleTop = true }
}
