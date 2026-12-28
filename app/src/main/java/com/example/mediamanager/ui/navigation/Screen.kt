package com.example.mediamanager.ui.navigation

sealed class Screen(val route: String) {
    // Main tabs
    data object Dashboard : Screen("dashboard")
    data object LibrarySearch : Screen("library?query={query}")
    data object Discovery : Screen("discovery")
    data object Movies : Screen("movies")
    data object TVShows : Screen("tvshows")
    data object Downloads : Screen("downloads")
    data object Calendar : Screen("calendar")
    data object Server : Screen("server")
    data object Operations : Screen("operations")
    data object Settings : Screen("settings")
    data object UnraidSettings : Screen("settings/unraid")
    data object ArrManagement : Screen("settings/arr-management")
    data object More : Screen("more")
    data object WhatsNew : Screen("whats_new")
    /** SABnzbd warnings (Downloads overflow menu / Settings → Troubleshooting). */
    data object SabWarnings : Screen("sab_warnings")
    data object AddDefaults : Screen("add_defaults")

    // Movie detail screens
    data object MovieDetail : Screen("movies/movie/{movieId}") {
        fun createRoute(movieId: Int) = "movies/movie/$movieId"
    }
    data object RadarrCollections : Screen("movies/collections")
    data object AddMovie : Screen("movies/add?tmdbId={tmdbId}&source={source}") {
        fun createRoute(tmdbId: Int? = null, source: String? = null): String {
            val params = buildList {
                tmdbId?.let { add("tmdbId=$it") }
                source?.let { add("source=$it") }
            }
            return if (params.isEmpty()) "movies/add" else "movies/add?${params.joinToString("&")}"
        }
    }

    // TV Show detail screens
    data object SeriesDetail : Screen("tvshows/series/{seriesId}") {
        fun createRoute(seriesId: Int) = "tvshows/series/$seriesId"
    }
    data object AddSeries : Screen("tvshows/add?tvdbId={tvdbId}&source={source}") {
        fun createRoute(tvdbId: Int? = null, source: String? = null): String {
            val params = buildList {
                tvdbId?.let { add("tvdbId=$it") }
                source?.let { add("source=$it") }
            }
            return if (params.isEmpty()) "tvshows/add" else "tvshows/add?${params.joinToString("&")}"
        }
    }

    // TMDB detail screens (for Dashboard content)
    data object TmdbMovieDetail : Screen("tmdb/movie/{tmdbId}?source={source}") {
        fun createRoute(tmdbId: Int, source: String = Dashboard.route) = "tmdb/movie/$tmdbId?source=$source"
    }
    data object TmdbTVShowDetail : Screen("tmdb/tv/{tmdbId}?source={source}") {
        fun createRoute(tmdbId: Int, source: String = Dashboard.route) = "tmdb/tv/$tmdbId?source=$source"
    }

    companion object {
        // Getters avoid a circular class-initialization path when BottomNavItem
        // initializes Screen.Dashboard while Screen's companion is loading.
        val mainRoutes: List<String>
            get() = listOf(
                Dashboard.route,
                Discovery.route,
                Movies.route,
                TVShows.route,
                Downloads.route,
                Calendar.route
            )

        val secondaryRoutes: List<String>
            get() = listOf(
                Server.route,
                Operations.route,
                Settings.route
            )

        val topLevelTabRoutes: Set<String>
            get() = (mainRoutes + secondaryRoutes).toSet()

        val tvRootRoutes: List<String>
            get() = mainRoutes + secondaryRoutes

        /**
         * Destinations reached from the compact "More" tab. While any of these is current the
         * bottom bar highlights More.
         */
        val moreRoutes: List<String>
            get() = listOf(
                Downloads.route,
                Calendar.route,
                Server.route,
                Operations.route,
                Settings.route,
                WhatsNew.route
            )

        /** Routes that show the bottom bar on compact phones. */
        val compactNavigationRoutes: List<String>
            get() = listOf(
                Dashboard.route,
                Discovery.route,
                Movies.route,
                TVShows.route,
                More.route
            ) + moreRoutes

        /** Routes that show the rail / permanent sidebar on medium and expanded windows. */
        val wideNavigationRoutes: List<String>
            get() = mainRoutes + secondaryRoutes + listOf(WhatsNew.route)
    }
}
