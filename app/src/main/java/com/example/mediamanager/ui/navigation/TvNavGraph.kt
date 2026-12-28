package com.example.mediamanager.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.mediamanager.ui.screens.adddefaults.AddDefaultsScreen
import com.example.mediamanager.ui.screens.calendar.CalendarScreen
import com.example.mediamanager.ui.screens.downloads.DownloadsScreen
import com.example.mediamanager.ui.screens.downloads.SabWarningsScreen
import com.example.mediamanager.ui.screens.management.ArrManagementScreen
import com.example.mediamanager.ui.screens.operations.OperationsScreen
import com.example.mediamanager.ui.screens.radarr.AddMovieScreen
import com.example.mediamanager.ui.screens.radarr.MovieDetailScreen
import com.example.mediamanager.ui.screens.radarr.RadarrCollectionsScreen
import com.example.mediamanager.ui.screens.server.ServerScreen
import com.example.mediamanager.ui.screens.settings.UnraidSettingsScreen
import com.example.mediamanager.ui.screens.sonarr.AddSeriesScreen
import com.example.mediamanager.ui.screens.sonarr.SeriesDetailScreen
import com.example.mediamanager.ui.screens.tmdb.TmdbMovieDetailScreen
import com.example.mediamanager.ui.screens.tmdb.TmdbTVShowDetailScreen
import com.example.mediamanager.ui.screens.tv.TvDashboardScreen
import com.example.mediamanager.ui.screens.tv.TvDiscoveryScreen
import com.example.mediamanager.ui.screens.tv.TvMoviesScreen
import com.example.mediamanager.ui.screens.tv.TvSettingsScreen
import com.example.mediamanager.ui.screens.tv.TvShowsScreen
import com.example.mediamanager.ui.screens.whatsnew.WhatsNewScreen
import com.example.mediamanager.widget.WidgetUpdater

/**
 * Deep link URI scheme for the app
 */
private const val DEEP_LINK_SCHEME = "mediamanager"

private fun NavHostController.markLibraryUpdated(route: String) {
    WidgetUpdater.requestRefresh(context)
    try {
        getBackStackEntry(route).savedStateHandle["library_updated"] = true
    } catch (_: IllegalArgumentException) {
        // Route is not on the back stack.
    }
}

private fun String?.toSourceMainRoute(): String {
    return if (this == Screen.Discovery.route) Screen.Discovery.route else Screen.Dashboard.route
}

/**
 * TV-optimized navigation graph.
 * Uses TV-specific screens for main destinations while reusing
 * detail screens from the mobile version (they work well on TV too).
 */
@Composable
fun TvNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Dashboard.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        // Dashboard (Home) screen - TV optimized
        composable(Screen.Dashboard.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            TvDashboardScreen(
                onSettingsClick = { navController.navigate(Screen.Settings.route) },
                onMovieClick = { tmdbId, libraryId ->
                    if (libraryId != null) {
                        navController.navigate(Screen.MovieDetail.createRoute(libraryId))
                    } else {
                        navController.navigate(
                            Screen.TmdbMovieDetail.createRoute(
                                tmdbId = tmdbId,
                                source = Screen.Dashboard.route
                            )
                        )
                    }
                },
                onTVShowClick = { tmdbId, libraryId ->
                    if (libraryId != null) {
                        navController.navigate(Screen.SeriesDetail.createRoute(libraryId))
                    } else {
                        navController.navigate(
                            Screen.TmdbTVShowDetail.createRoute(
                                tmdbId = tmdbId,
                                source = Screen.Dashboard.route
                            )
                        )
                    }
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        // Discovery screen - TV optimized
        composable(Screen.Discovery.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            TvDiscoveryScreen(
                onSettingsClick = { navController.navigate(Screen.Settings.route) },
                onMovieClick = { tmdbId, libraryId ->
                    if (libraryId != null) {
                        navController.navigate(Screen.MovieDetail.createRoute(libraryId))
                    } else {
                        navController.navigate(
                            Screen.TmdbMovieDetail.createRoute(
                                tmdbId = tmdbId,
                                source = Screen.Discovery.route
                            )
                        )
                    }
                },
                onTVShowClick = { tmdbId, libraryId ->
                    if (libraryId != null) {
                        navController.navigate(Screen.SeriesDetail.createRoute(libraryId))
                    } else {
                        navController.navigate(
                            Screen.TmdbTVShowDetail.createRoute(
                                tmdbId = tmdbId,
                                source = Screen.Discovery.route
                            )
                        )
                    }
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        // Movies screen - TV optimized
        composable(Screen.Movies.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            TvMoviesScreen(
                onSettingsClick = { navController.navigate(Screen.Settings.route) },
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onAddMovieClick = {
                    navController.navigate(Screen.AddMovie.route)
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        // Movie Detail - reuse mobile version (works well on TV)
        composable(
            route = Screen.MovieDetail.route,
            arguments = listOf(navArgument("movieId") { type = NavType.IntType }),
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://movie/{movieId}" }
            )
        ) { backStackEntry ->
            val movieId = backStackEntry.arguments?.getInt("movieId") ?: return@composable
            val finishDetail = {
                navController.markLibraryUpdated(Screen.Movies.route)
                navController.markLibraryUpdated(Screen.Dashboard.route)
                navController.markLibraryUpdated(Screen.Discovery.route)
                navController.popBackStack()
                Unit
            }
            MovieDetailScreen(
                movieId = movieId,
                onBackClick = finishDetail,
                onDeleted = finishDetail
            )
        }

        composable(Screen.RadarrCollections.route) {
            RadarrCollectionsScreen(onBackClick = { navController.popBackStack() })
        }

        // Add Movie - reuse mobile version
        composable(
            route = Screen.AddMovie.route,
            arguments = listOf(
                navArgument("tmdbId") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("source") {
                    type = NavType.StringType
                    defaultValue = Screen.Dashboard.route
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://add/movie" }
            )
        ) { backStackEntry ->
            val sourceRoute = backStackEntry.arguments
                ?.getString("source")
                .toSourceMainRoute()

            AddMovieScreen(
                onBackClick = { navController.popBackStack() },
                tvMode = true,
                onMovieAdded = { movieId ->
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)

                    val fromTmdbFlow = navController.previousBackStackEntry
                        ?.destination?.route == Screen.TmdbMovieDetail.route
                    if (fromTmdbFlow) {
                        navController.popBackStack(sourceRoute, inclusive = false)
                    } else {
                        navController.markLibraryUpdated(Screen.Movies.route)
                        navController.popBackStack()
                    }
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                }
            )
        }

        // TV Shows screen - TV optimized
        composable(Screen.TVShows.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            TvShowsScreen(
                onSettingsClick = { navController.navigate(Screen.Settings.route) },
                onSeriesClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                },
                onAddSeriesClick = {
                    navController.navigate(Screen.AddSeries.route)
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        // Series Detail - reuse mobile version
        composable(
            route = Screen.SeriesDetail.route,
            arguments = listOf(navArgument("seriesId") { type = NavType.IntType }),
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://tvshow/{seriesId}" }
            )
        ) { backStackEntry ->
            val seriesId = backStackEntry.arguments?.getInt("seriesId") ?: return@composable
            val finishDetail = {
                navController.markLibraryUpdated(Screen.TVShows.route)
                navController.markLibraryUpdated(Screen.Dashboard.route)
                navController.markLibraryUpdated(Screen.Discovery.route)
                navController.popBackStack()
                Unit
            }
            SeriesDetailScreen(
                seriesId = seriesId,
                onBackClick = finishDetail,
                onDeleted = finishDetail
            )
        }

        // Add Series - reuse mobile version
        composable(
            route = Screen.AddSeries.route,
            arguments = listOf(
                navArgument("tvdbId") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("source") {
                    type = NavType.StringType
                    defaultValue = Screen.Dashboard.route
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://add/tv" }
            )
        ) { backStackEntry ->
            val sourceRoute = backStackEntry.arguments
                ?.getString("source")
                .toSourceMainRoute()

            AddSeriesScreen(
                onBackClick = { navController.popBackStack() },
                tvMode = true,
                onSeriesAdded = { seriesId ->
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)

                    val fromTmdbFlow = navController.previousBackStackEntry
                        ?.destination?.route == Screen.TmdbTVShowDetail.route
                    if (fromTmdbFlow) {
                        navController.popBackStack(sourceRoute, inclusive = false)
                    } else {
                        navController.markLibraryUpdated(Screen.TVShows.route)
                        navController.popBackStack()
                    }
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                }
            )
        }

        // Downloads screen - reuse mobile version (works on TV)
        composable(
            route = Screen.Downloads.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://downloads" },
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://downloads/{section}" }
            )
        ) {
            DownloadsScreen(
                initialSection = it.arguments?.getString("section"),
                onSettingsClick = {
                    navController.navigate(Screen.Settings.route)
                },
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onSeriesClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                }
            )
        }

        // Calendar screen - reuse mobile version
        composable(
            route = Screen.Calendar.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://calendar" }
            )
        ) {
            CalendarScreen(
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onTVShowClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                },
                onSettingsClick = {
                    navController.navigate(Screen.Settings.route)
                }
            )
        }

        // Server screen - reuse mobile version
        composable(
            route = Screen.Server.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://server" }
            )
        ) {
            ServerScreen(
                onSettingsClick = { navController.navigate(Screen.UnraidSettings.route) },
                onBackClick = { navController.popBackStack() }
            )
        }

        // Operations screen
        composable(
            route = Screen.Operations.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://operations" }
            )
        ) {
            OperationsScreen(
                onBackClick = { navController.popBackStack() },
                onNavigate = { route -> navController.navigate(route) }
            )
        }

        // Settings screen - TV optimized version
        composable(Screen.UnraidSettings.route) {
            UnraidSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Screen.Settings.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://settings" }
            )
        ) {
            TvSettingsScreen(
                onOpenArrManagement = { navController.navigate(Screen.ArrManagement.route) },
                onOpenUnraid = { navController.navigate(Screen.UnraidSettings.route) },
                onOpenOperations = { navController.navigate(Screen.Operations.route) }
            )
        }

        composable(Screen.AddDefaults.route) {
            AddDefaultsScreen(onBackClick = { navController.popBackStack() })
        }

        composable(
            route = Screen.WhatsNew.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://whatsnew" }
            )
        ) {
            WhatsNewScreen(onBackClick = { navController.popBackStack() })
        }

        composable(Screen.ArrManagement.route) {
            ArrManagementScreen(onBackClick = { navController.popBackStack() })
        }

        composable(Screen.SabWarnings.route) {
            SabWarningsScreen(onBackClick = { navController.popBackStack() })
        }

        // TMDB Movie Detail - reuse mobile version
        composable(
            route = Screen.TmdbMovieDetail.route,
            arguments = listOf(
                navArgument("tmdbId") { type = NavType.IntType },
                navArgument("source") {
                    type = NavType.StringType
                    defaultValue = Screen.Dashboard.route
                }
            )
        ) { backStackEntry ->
            val tmdbId = backStackEntry.arguments?.getInt("tmdbId") ?: return@composable
            val sourceRoute = backStackEntry.arguments
                ?.getString("source")
                .toSourceMainRoute()

            TmdbMovieDetailScreen(
                movieId = tmdbId,
                onBackClick = { navController.popBackStack() },
                onAddToLibrary = { movieTmdbId ->
                    navController.navigate(
                        Screen.AddMovie.createRoute(
                            tmdbId = movieTmdbId,
                            source = sourceRoute
                        )
                    )
                },
                onAddedToLibrary = { movieId ->
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)
                    navController.markLibraryUpdated(Screen.Movies.route)
                    navController.popBackStack()
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                }
            )
        }

        // TMDB TV Show Detail - reuse mobile version
        composable(
            route = Screen.TmdbTVShowDetail.route,
            arguments = listOf(
                navArgument("tmdbId") { type = NavType.IntType },
                navArgument("source") {
                    type = NavType.StringType
                    defaultValue = Screen.Dashboard.route
                }
            )
        ) { backStackEntry ->
            val tmdbId = backStackEntry.arguments?.getInt("tmdbId") ?: return@composable
            val sourceRoute = backStackEntry.arguments
                ?.getString("source")
                .toSourceMainRoute()

            TmdbTVShowDetailScreen(
                tvShowId = tmdbId,
                onBackClick = { navController.popBackStack() },
                onAddToLibrary = { _, tvdbId ->
                    navController.navigate(
                        tvdbId?.let {
                            Screen.AddSeries.createRoute(
                                tvdbId = it,
                                source = sourceRoute
                            )
                        } ?: Screen.AddSeries.createRoute(source = sourceRoute)
                    )
                },
                onAddedToLibrary = { seriesId ->
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)
                    navController.markLibraryUpdated(Screen.TVShows.route)
                    navController.popBackStack()
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                }
            )
        }
    }
}
