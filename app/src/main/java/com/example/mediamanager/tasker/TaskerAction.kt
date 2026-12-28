package com.example.mediamanager.tasker

/**
 * Available Tasker plugin actions for MediaManager
 */
enum class TaskerAction(val displayName: String, val description: String) {
    // Movie actions
    GET_MOVIE_COUNT("Get Movie Count", "Returns the total number of movies in your Radarr library"),
    GET_MOVIE_INFO("Get Movie Info", "Get detailed information about a specific movie by ID"),
    SEARCH_MOVIES("Search Movies", "Search for movies in Radarr by title"),
    ADD_MOVIE("Add Movie", "Add a new movie to Radarr by TMDB ID"),
    TRIGGER_MOVIE_SEARCH("Trigger Movie Search", "Trigger a search for a specific movie"),
    REFRESH_MOVIES("Refresh Movies", "Refresh Radarr movie library metadata"),

    // TV Show actions
    GET_SERIES_COUNT("Get TV Show Count", "Returns the total number of TV shows in your Sonarr library"),
    GET_SERIES_INFO("Get TV Show Info", "Get detailed information about a specific TV show by ID"),
    SEARCH_SERIES("Search TV Shows", "Search for TV shows in Sonarr by title"),
    ADD_SERIES("Add TV Show", "Add a new TV show to Sonarr by TVDB ID"),
    TRIGGER_SERIES_SEARCH("Trigger TV Show Search", "Trigger a search for a specific TV show"),
    REFRESH_SERIES("Refresh TV Shows", "Refresh Sonarr TV show library metadata"),

    // Download actions
    GET_DOWNLOAD_QUEUE("Get Download Queue", "Get the current download queue status from SABnzbd"),
    GET_WANTED_COUNT("Get Wanted Count", "Get the count of wanted/missing items"),

    // Subtitle actions
    GET_SUBTITLE_GAP_COUNT("Get Subtitle Gap Count", "Get the count of movies and episodes missing subtitles from Bazarr"),
    SEARCH_ALL_MISSING_SUBTITLES("Search All Missing Subtitles", "Trigger a search for all missing subtitles in Bazarr"),
    GET_SUBTITLE_WANTED_LIST("Get Subtitle Wanted List", "Get the list of items missing subtitles from Bazarr"),

    // System actions
    TEST_CONNECTION("Test Connection", "Test connection to all configured services");

    companion object {
        fun fromDisplayName(name: String): TaskerAction? {
            return entries.find { it.displayName == name }
        }
    }
}
