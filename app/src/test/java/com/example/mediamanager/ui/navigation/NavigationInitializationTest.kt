package com.example.mediamanager.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationInitializationTest {

    @Test
    fun navigationItemsAndRootRoutesCanInitializeTogether() {
        assertEquals(Screen.Dashboard.route, bottomNavItems.first().route)
        assertTrue(Screen.mainRoutes.contains(Screen.Dashboard.route))
        assertTrue(expandedNavItems.any { it.route == Screen.Settings.route })
        assertTrue(expandedNavItems.any { it.route == Screen.Operations.route })
        assertTrue(Screen.tvRootRoutes.containsAll(Screen.secondaryRoutes))
    }

    @Test
    fun compactBarMatchesIosTabsWithMore() {
        assertEquals(
            listOf(
                Screen.Dashboard.route,
                Screen.Discovery.route,
                Screen.Movies.route,
                Screen.TVShows.route,
                Screen.More.route
            ),
            bottomNavItems.map { it.route }
        )
        assertEquals("More", bottomNavItems.last().title)
    }

    @Test
    fun moreTabHighlightsForItsDestinations() {
        listOf(
            Screen.Downloads.route,
            Screen.Calendar.route,
            Screen.Server.route,
            Screen.Operations.route,
            Screen.Settings.route,
            Screen.WhatsNew.route
        ).forEach { route ->
            assertTrue(route, moreNavItem.matchesRoute(route))
            assertTrue(route, Screen.compactNavigationRoutes.contains(route))
        }
        assertTrue(moreNavItem.matchesRoute(Screen.More.route))
        assertFalse(moreNavItem.matchesRoute(Screen.Movies.route))
    }

    @Test
    fun wideNavigationShowsAllEightDestinationsPlusOperations() {
        val routes = expandedNavItems.map { it.route }
        assertEquals(9, routes.size)
        assertTrue(
            routes.containsAll(
                listOf(
                    Screen.Dashboard.route,
                    Screen.Discovery.route,
                    Screen.Movies.route,
                    Screen.TVShows.route,
                    Screen.Downloads.route,
                    Screen.Calendar.route,
                    Screen.Server.route,
                    Screen.Settings.route,
                    Screen.Operations.route
                )
            )
        )
        assertEquals("Unraid", expandedNavItems.first { it.route == Screen.Server.route }.title)
    }

    @Test
    fun tvNavigationKeepsItsDestinations() {
        assertEquals(Screen.tvRootRoutes.toSet() - Screen.ArrManagement.route, tvNavItems.map { it.route }.toSet())
    }

    @Test
    fun wideNavigationExcludesCompactMoreHubAndSettingsSubScreens() {
        assertFalse(Screen.wideNavigationRoutes.contains(Screen.More.route))
        assertFalse(Screen.wideNavigationRoutes.contains(Screen.ArrManagement.route))
        assertFalse(Screen.compactNavigationRoutes.contains(Screen.ArrManagement.route))
        assertFalse(Screen.moreRoutes.contains(Screen.ArrManagement.route))
        assertEquals(9, Screen.topLevelTabRoutes.size)
    }
}
