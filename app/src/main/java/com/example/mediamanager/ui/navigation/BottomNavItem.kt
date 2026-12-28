package com.example.mediamanager.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy

/**
 * A top-level navigation destination.
 *
 * @param matchingRoutes Additional routes that should highlight this item (e.g. the More tab
 * stays selected while Downloads, Calendar, Server... are shown on compact phones).
 */
data class BottomNavItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val matchingRoutes: List<String> = emptyList()
)

/** True when [destination] (or a parent graph) is this item's route or one of its [BottomNavItem.matchingRoutes]. */
fun BottomNavItem.isSelected(destination: NavDestination?): Boolean {
    if (destination == null) return false
    return destination.hierarchy.any { it.route == route || it.route in matchingRoutes }
}

/** True when [route] is this item's route or one of its [BottomNavItem.matchingRoutes]. */
fun BottomNavItem.matchesRoute(route: String?): Boolean =
    route != null && (route == this.route || route in matchingRoutes)

private object NavItems {
    val home = BottomNavItem(
        title = "Home",
        route = Screen.Dashboard.route,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    )
    val discover = BottomNavItem(
        title = "Discover",
        route = Screen.Discovery.route,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore
    )
    val movies = BottomNavItem(
        title = "Movies",
        route = Screen.Movies.route,
        selectedIcon = Icons.Filled.Movie,
        unselectedIcon = Icons.Outlined.Movie
    )
    val tvShows = BottomNavItem(
        title = "TV Shows",
        route = Screen.TVShows.route,
        selectedIcon = Icons.Filled.Tv,
        unselectedIcon = Icons.Outlined.Tv
    )
    val downloads = BottomNavItem(
        title = "Downloads",
        route = Screen.Downloads.route,
        selectedIcon = Icons.Filled.Download,
        unselectedIcon = Icons.Outlined.Download
    )
    val calendar = BottomNavItem(
        title = "Calendar",
        route = Screen.Calendar.route,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    )
    val unraid = BottomNavItem(
        title = "Unraid",
        route = Screen.Server.route,
        selectedIcon = Icons.Filled.Storage,
        unselectedIcon = Icons.Outlined.Storage
    )
    val operations = BottomNavItem(
        title = "Operations",
        route = Screen.Operations.route,
        selectedIcon = Icons.Filled.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive
    )
    val settings = BottomNavItem(
        title = "Settings",
        route = Screen.Settings.route,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        matchingRoutes = listOf(Screen.WhatsNew.route)
    )
    val more = BottomNavItem(
        title = "More",
        route = Screen.More.route,
        selectedIcon = Icons.Filled.MoreHoriz,
        unselectedIcon = Icons.Outlined.MoreHoriz,
        matchingRoutes = Screen.moreRoutes
    )
}

/** The "More" tab item (compact phones). */
val moreNavItem: BottomNavItem get() = NavItems.more

/**
 * Compact phones (iOS tab bar parity): Home, Discover, Movies, TV Shows, More.
 * Downloads, Calendar, Unraid, Operations, Settings and What's New live on the More screen.
 */
val bottomNavItems: List<BottomNavItem>
    get() = listOf(NavItems.home, NavItems.discover, NavItems.movies, NavItems.tvShows, NavItems.more)

/**
 * Medium (rail) and expanded (sidebar) windows: all 8 iOS destinations plus Operations.
 */
val expandedNavItems: List<BottomNavItem>
    get() = listOf(
        NavItems.home,
        NavItems.discover,
        NavItems.movies,
        NavItems.tvShows,
        NavItems.downloads,
        NavItems.calendar,
        NavItems.unraid,
        NavItems.operations,
        NavItems.settings
    )

/** Alias of [expandedNavItems] for the navigation rail. */
val railNavItems: List<BottomNavItem>
    get() = expandedNavItems

/** Android TV drawer destinations. */
val tvNavItems: List<BottomNavItem>
    get() = listOf(
        NavItems.home,
        NavItems.discover,
        NavItems.movies,
        NavItems.tvShows,
        NavItems.downloads,
        NavItems.calendar,
        NavItems.operations,
        NavItems.unraid,
        NavItems.settings.copy(matchingRoutes = emptyList())
    )
