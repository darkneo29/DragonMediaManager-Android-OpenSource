package com.example.mediamanager.wear.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.example.mediamanager.wear.ui.screens.*

@Composable
fun WearNavGraph() {
    val navController = rememberSwipeDismissableNavController()

    SwipeDismissableNavHost(
        navController = navController,
        startDestination = WearScreen.Home.route
    ) {
        composable(WearScreen.Home.route) {
            HomeScreen(
                onNavigateToSummary = { navController.navigate(WearScreen.Summary.route) },
                onNavigateToFind = { navController.navigate(WearScreen.Find.route) },
                onNavigateToDownloads = { navController.navigate(WearScreen.Downloads.route) },
                onNavigateToUpcoming = { navController.navigate(WearScreen.Upcoming.route) },
                onNavigateToSubtitleStatus = {
                    navController.navigate(WearScreen.SubtitleStatus.route)
                },
                onNavigateToNotConfigured = {
                    navController.navigate(WearScreen.NotConfigured.route) {
                        popUpTo(WearScreen.Home.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = WearScreen.Search.route,
            arguments = listOf(navArgument("mediaType") { type = NavType.StringType })
        ) { backStackEntry ->
            val mediaType = backStackEntry.arguments?.getString("mediaType") ?: "movie"
            SearchScreen(
                mediaType = mediaType,
                onSearchSubmit = { query ->
                    navController.navigate(WearScreen.Results.createRoute(mediaType, query)) {
                        popUpTo(WearScreen.Search.route) { inclusive = true }
                    }
                },
                onNavigateHome = {
                    navController.popBackStack(WearScreen.Home.route, inclusive = false)
                }
            )
        }

        composable(
            route = WearScreen.Results.route,
            arguments = listOf(
                navArgument("mediaType") { type = NavType.StringType },
                navArgument("query") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val mediaType = backStackEntry.arguments?.getString("mediaType") ?: "movie"
            val query = backStackEntry.arguments?.getString("query") ?: ""
            ResultsScreen(
                mediaType = mediaType,
                query = query,
                onItemSelected = { index ->
                    navController.navigate(WearScreen.Add.createRoute(mediaType, index))
                },
                onSearchAgain = {
                    navController.navigate(WearScreen.Search.createRoute(mediaType)) {
                        popUpTo(WearScreen.Results.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateHome = {
                    navController.popBackStack(WearScreen.Home.route, inclusive = false)
                }
            )
        }

        composable(
            route = WearScreen.Add.route,
            arguments = listOf(
                navArgument("mediaType") { type = NavType.StringType },
                navArgument("itemIndex") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val mediaType = backStackEntry.arguments?.getString("mediaType") ?: "movie"
            val itemIndex = backStackEntry.arguments?.getInt("itemIndex") ?: 0
            AddScreen(
                mediaType = mediaType,
                itemIndex = itemIndex,
                onSuccess = {
                    navController.popBackStack(WearScreen.Home.route, inclusive = false)
                },
                onBack = { navController.popBackStack() },
                onNavigateHome = {
                    navController.popBackStack(WearScreen.Home.route, inclusive = false)
                }
            )
        }

        composable(WearScreen.Find.route) {
            FindScreen(
                onVoiceSearch = { mediaType ->
                    navController.navigate(WearScreen.Search.createRoute(mediaType))
                },
                onTypedSearch = { mediaType, query ->
                    navController.navigate(WearScreen.Results.createRoute(mediaType, query))
                }
            )
        }

        composable(WearScreen.Downloads.route) {
            DownloadsScreen()
        }

        composable(WearScreen.Summary.route) { entry ->
            val home = remember(entry) { navController.getBackStackEntry(WearScreen.Home.route) }
            WearSummaryScreen(hiltViewModel(home))
        }

        composable(WearScreen.Upcoming.route) {
            UpcomingScreen()
        }

        composable(WearScreen.SubtitleStatus.route) {
            SubtitleStatusScreen(
                onNavigateHome = {
                    navController.popBackStack(WearScreen.Home.route, inclusive = false)
                }
            )
        }

        composable(WearScreen.NotConfigured.route) {
            NotConfiguredScreen(
                onConfigured = {
                    navController.navigate(WearScreen.Home.route) {
                        popUpTo(WearScreen.NotConfigured.route) { inclusive = true }
                    }
                }
            )
        }
    }
}
