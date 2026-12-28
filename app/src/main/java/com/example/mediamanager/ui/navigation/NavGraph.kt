package com.example.mediamanager.ui.navigation

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.mediamanager.ui.components.ApiKeyGuideService
import com.example.mediamanager.ui.screens.adddefaults.AddDefaultsScreen
import com.example.mediamanager.ui.screens.calendar.CalendarScreen
import com.example.mediamanager.ui.screens.dashboard.DashboardScreen
import com.example.mediamanager.ui.screens.dashboard.HomeActions
import com.example.mediamanager.ui.screens.discovery.DiscoveryScreen
import com.example.mediamanager.ui.screens.downloads.DownloadsScreen
import com.example.mediamanager.ui.screens.more.MoreScreen
import com.example.mediamanager.ui.screens.whatsnew.WhatsNewScreen
import com.example.mediamanager.ui.screens.radarr.AddMovieScreen
import com.example.mediamanager.ui.screens.radarr.MovieDetailScreen
import com.example.mediamanager.ui.screens.radarr.RadarrScreen
import com.example.mediamanager.ui.screens.radarr.RadarrCollectionsScreen
import com.example.mediamanager.ui.screens.server.ServerScreen
import com.example.mediamanager.ui.screens.settings.UnraidSettingsScreen
import com.example.mediamanager.ui.screens.settings.SettingsScreen
import com.example.mediamanager.ui.screens.management.ArrManagementScreen
import com.example.mediamanager.ui.screens.operations.OperationsScreen
import com.example.mediamanager.ui.screens.sonarr.AddSeriesScreen
import com.example.mediamanager.ui.screens.sonarr.SeriesDetailScreen
import com.example.mediamanager.ui.screens.sonarr.SonarrScreen
import com.example.mediamanager.ui.screens.tmdb.TmdbMovieDetailScreen
import com.example.mediamanager.ui.screens.tmdb.TmdbTVShowDetailScreen
import com.example.mediamanager.ui.util.NavigationType
import com.example.mediamanager.ui.util.adaptiveNavigationType
import com.example.mediamanager.widget.WidgetUpdater

/**
 * Deep link URI scheme for the app
 */
private const val DEEP_LINK_SCHEME = "mediamanager"

private fun NavHostController.markLibraryUpdated(route: String) {
    // Library mutations change upcoming releases; the widget refresh is deduplicated work.
    WidgetUpdater.requestRefresh(context)
    try {
        getBackStackEntry(route).savedStateHandle["library_updated"] = true
    } catch (_: IllegalArgumentException) {
        // Route is not on the back stack.
    }
}

/** Switches to a bottom-bar / rail destination the same way the navigation bar does. */
private fun NavHostController.navigateToMainTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = route != Screen.Dashboard.route
    }
}

private const val SETUP_SERVICE = "setup_service"

private fun NavHostController.configureService(service: ApiKeyGuideService) {
    if (service == ApiKeyGuideService.UNRAID) {
        navigate(Screen.UnraidSettings.route)
        return
    }
    navigate(Screen.Settings.route)
    currentBackStackEntry?.savedStateHandle?.set(SETUP_SERVICE, service.name)
}

private fun String?.toSourceMainRoute(): String {
    return if (this == Screen.Discovery.route) Screen.Discovery.route else Screen.Dashboard.route
}

@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Dashboard.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        val dashboard: @Composable (NavBackStackEntry, String?) -> Unit = { backStackEntry, search ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            DashboardScreen(
                initialSearch = search,
                onCloseSearch = {
                    if (!navController.popBackStack(Screen.Dashboard.route, inclusive = false)) {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.LibrarySearch.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                actions = HomeActions(
                    onMovieClick = { movieId ->
                        navController.navigate(Screen.MovieDetail.createRoute(movieId))
                    },
                    onSeriesClick = { seriesId ->
                        navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                    },
                    onOpenMovies = { navController.navigateToMainTab(Screen.Movies.route) },
                    onOpenTVShows = { navController.navigateToMainTab(Screen.TVShows.route) },
                    onServerClick = { navController.navigateToMainTab(Screen.Server.route) },
                    onDownloadsClick = { navController.navigateToMainTab(Screen.Downloads.route) },
                    onDiscoveryClick = { navController.navigateToMainTab(Screen.Discovery.route) },
                    onOperationsClick = { navController.navigateToMainTab(Screen.Operations.route) },
                    onConfigureService = navController::configureService,
                    onSettingsClick = { navController.navigateToMainTab(Screen.Settings.route) }
                ),
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        composable(Screen.Dashboard.route) { dashboard(it, null) }
        composable(
            route = Screen.LibrarySearch.route,
            arguments = listOf(navArgument("query") { type = NavType.StringType; defaultValue = "" }),
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://library?query={query}" })
        ) { entry ->
            dashboard(entry, entry.arguments?.getString("query").orEmpty().take(500))
        }

        // Discovery screen
        composable(Screen.Discovery.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            DiscoveryScreen(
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
                onSettingsClick = {
                    navController.configureService(ApiKeyGuideService.TMDB)
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

        // Movies screens (formerly Radarr)
        composable(Screen.Movies.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            RadarrScreen(
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onAddMovieClick = {
                    navController.navigate(Screen.AddMovie.route)
                },
                onCollectionsClick = {
                    navController.navigate(Screen.RadarrCollections.route)
                },
                onSettingsClick = {
                    navController.configureService(ApiKeyGuideService.RADARR)
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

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
                onMovieAdded = { movieId ->
                    // Signal discovery-related screens to refresh their library badges.
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)

                    // If coming from TMDB detail flow, pop back to the source main tab.
                    val fromTmdbFlow = navController.previousBackStackEntry
                        ?.destination?.route == Screen.TmdbMovieDetail.route
                    if (fromTmdbFlow) {
                        navController.popBackStack(sourceRoute, inclusive = false)
                    } else {
                        navController.markLibraryUpdated(Screen.Movies.route)
                        navController.popBackStack()
                    }
                    // Navigate to the detail screen of the newly added movie
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                }
            )
        }

        // TV Shows screens (formerly Sonarr)
        composable(Screen.TVShows.route) { backStackEntry ->
            val libraryUpdated by backStackEntry.savedStateHandle
                .getStateFlow("library_updated", false)
                .collectAsStateWithLifecycle()

            SonarrScreen(
                onSeriesClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                },
                onAddSeriesClick = {
                    navController.navigate(Screen.AddSeries.route)
                },
                onSettingsClick = {
                    navController.configureService(ApiKeyGuideService.SONARR)
                },
                libraryUpdated = libraryUpdated,
                onLibraryUpdateHandled = {
                    backStackEntry.savedStateHandle["library_updated"] = false
                }
            )
        }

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
                onSeriesAdded = { seriesId ->
                    // Signal discovery-related screens to refresh their library badges.
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)

                    // If coming from TMDB detail flow, pop back to the source main tab.
                    val fromTmdbFlow = navController.previousBackStackEntry
                        ?.destination?.route == Screen.TmdbTVShowDetail.route
                    if (fromTmdbFlow) {
                        navController.popBackStack(sourceRoute, inclusive = false)
                    } else {
                        navController.markLibraryUpdated(Screen.TVShows.route)
                        navController.popBackStack()
                    }
                    // Navigate to the detail screen of the newly added series
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                }
            )
        }

        // Downloads screen
        composable(
            route = Screen.Downloads.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://downloads" },
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://downloads/{section}" }
            )
        ) {
            val showBack = adaptiveNavigationType() == NavigationType.BOTTOM_NAVIGATION &&
                navController.previousBackStackEntry != null
            DownloadsScreen(
                initialSection = it.arguments?.getString("section"),
                onConfigureSab = { navController.configureService(ApiKeyGuideService.SABNZBD) },
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onSeriesClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                },
                onSettingsClick = {
                    navController.navigateToMainTab(Screen.Settings.route)
                },
                onBackClick = if (showBack) ({ navController.popBackStack() }) else null
            )
        }

        // Calendar screen
        composable(
            route = Screen.Calendar.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://calendar" }
            )
        ) {
            val showBack = adaptiveNavigationType() == NavigationType.BOTTOM_NAVIGATION &&
                navController.previousBackStackEntry != null
            CalendarScreen(
                onMovieClick = { movieId ->
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                },
                onTVShowClick = { seriesId ->
                    navController.navigate(Screen.SeriesDetail.createRoute(seriesId))
                },
                onSettingsClick = {
                    navController.navigateToMainTab(Screen.Settings.route)
                },
                onBackClick = if (showBack) ({ navController.popBackStack() }) else null
            )
        }

        // Server screen
        composable(
            route = Screen.Server.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://server" }
            )
        ) {
            val showBack = adaptiveNavigationType() == NavigationType.BOTTOM_NAVIGATION &&
                navController.previousBackStackEntry != null
            ServerScreen(
                onSettingsClick = { navController.configureService(ApiKeyGuideService.UNRAID) },
                onBackClick = { navController.popBackStack() },
                showBackButton = showBack
            )
        }

        composable(
            route = Screen.Operations.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://operations" }
            )
        ) {
            val showBack = adaptiveNavigationType() == NavigationType.BOTTOM_NAVIGATION &&
                navController.previousBackStackEntry != null
            OperationsScreen(
                onBackClick = { navController.popBackStack() },
                onNavigate = { route ->
                    if (route in Screen.topLevelTabRoutes) {
                        navController.navigateToMainTab(route)
                    } else {
                        navController.navigate(route)
                    }
                },
                showBackButton = showBack
            )
        }

        // Settings screen
        composable(Screen.UnraidSettings.route) {
            UnraidSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Screen.Settings.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_SCHEME://settings" }
            )
        ) {
            val showBack = adaptiveNavigationType() == NavigationType.BOTTOM_NAVIGATION &&
                navController.previousBackStackEntry != null
            val serviceName = it.savedStateHandle.get<String>(SETUP_SERVICE)
            SettingsScreen(
                initialService = ApiKeyGuideService.entries.find { service -> service.name == serviceName },
                onBackClick = { navController.popBackStack() },
                onOpenArrManagement = { navController.navigate(Screen.ArrManagement.route) },
                onOpenUnraid = { navController.navigate(Screen.UnraidSettings.route) },
                onOpenOperations = { navController.navigateToMainTab(Screen.Operations.route) },
                onOpenWhatsNew = { navController.navigate(Screen.WhatsNew.route) },
                onOpenAddDefaults = { navController.navigate(Screen.AddDefaults.route) },
                onOpenSabWarnings = { navController.navigate(Screen.SabWarnings.route) },
                showBackButton = showBack
            )
        }

        // Add Defaults & Presets (shared by add screens, Discover Quick Add, Wear OS, Android Auto)
        composable(Screen.AddDefaults.route) {
            AddDefaultsScreen(onBackClick = { navController.popBackStack() })
        }

        // More (compact phones): hub for Downloads, Calendar, Unraid, Operations, Settings, What's New
        composable(Screen.More.route) {
            MoreScreen(
                onNavigate = { route ->
                    navController.navigate(route) { launchSingleTop = true }
                }
            )
        }

        // What's New feature log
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

        // SABnzbd warnings (linkable from Settings → Troubleshooting)
        composable(Screen.SabWarnings.route) {
            com.example.mediamanager.ui.screens.downloads.SabWarningsScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        // TMDB Movie Detail (from Dashboard)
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
                    // Navigate to Add Movie screen with tmdbId to pre-fill
                    navController.navigate(
                        Screen.AddMovie.createRoute(
                            tmdbId = movieTmdbId,
                            source = sourceRoute
                        )
                    )
                },
                onAddedToLibrary = { movieId ->
                    // Quick Add succeeded: refresh badges and open the new library item.
                    navController.markLibraryUpdated(Screen.Dashboard.route)
                    navController.markLibraryUpdated(Screen.Discovery.route)
                    navController.markLibraryUpdated(Screen.Movies.route)
                    navController.popBackStack()
                    navController.navigate(Screen.MovieDetail.createRoute(movieId))
                }
            )
        }

        // TMDB TV Show Detail (from Dashboard)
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
                    // Navigate to Add Series screen with tvdbId to pre-fill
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
