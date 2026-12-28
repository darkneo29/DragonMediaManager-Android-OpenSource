package com.example.mediamanager.domain.actions

/**
 * Stable internal contract for automation-style app capabilities.
 *
 * Tasker, future AppFunctions, shortcuts, widgets, and UI confirmation flows
 * should adapt into these request models instead of calling repositories
 * directly.
 */
enum class MediaActionSafetyLevel {
    READ_ONLY,
    SAFE_WRITE,
    CONFIRM_REQUIRED,
    DANGEROUS
}

enum class MediaActionSource {
    APP_UI,
    ANDROID_AUTO,
    TASKER,
    SHORTCUT,
    WIDGET,
    APP_FUNCTIONS
}

data class MediaActionMetadata(
    val id: String,
    val displayName: String,
    val description: String,
    val safetyLevel: MediaActionSafetyLevel
) {
    val requiresConfirmation: Boolean
        get() = safetyLevel == MediaActionSafetyLevel.CONFIRM_REQUIRED ||
            safetyLevel == MediaActionSafetyLevel.DANGEROUS
}

sealed interface MediaActionRequest {
    val source: MediaActionSource
    val metadata: MediaActionMetadata
    val parameterSummary: Map<String, Any?>
}

data class MediaActionResult(
    val metadata: MediaActionMetadata,
    val source: MediaActionSource,
    val success: Boolean,
    val message: String,
    val count: Int = 0,
    val payload: Map<String, Any?> = emptyMap(),
    val searchResults: List<Map<String, Any?>> = emptyList()
)

object MediaActionCatalog {
    val getMovieCount = MediaActionMetadata(
        id = "get_movie_count",
        displayName = "Get Movie Count",
        description = "Returns the total number of movies in the Radarr library.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getMovieInfo = MediaActionMetadata(
        id = "get_movie_info",
        displayName = "Get Movie Info",
        description = "Gets detailed information about a specific Radarr movie by ID.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val searchMovies = MediaActionMetadata(
        id = "search_movies",
        displayName = "Search Movies",
        description = "Searches Radarr/TMDB-style movie results by title.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val addMovie = MediaActionMetadata(
        id = "add_movie",
        displayName = "Add Movie",
        description = "Adds a movie to Radarr using a TMDB ID, quality profile, and root folder.",
        safetyLevel = MediaActionSafetyLevel.CONFIRM_REQUIRED
    )

    val triggerMovieSearch = MediaActionMetadata(
        id = "trigger_movie_search",
        displayName = "Trigger Movie Search",
        description = "Triggers a Radarr search command for an existing movie.",
        safetyLevel = MediaActionSafetyLevel.SAFE_WRITE
    )

    val refreshMovies = MediaActionMetadata(
        id = "refresh_movies",
        displayName = "Refresh Movies",
        description = "Refreshes the Radarr movie library metadata cache.",
        safetyLevel = MediaActionSafetyLevel.SAFE_WRITE
    )

    val getSeriesCount = MediaActionMetadata(
        id = "get_series_count",
        displayName = "Get TV Show Count",
        description = "Returns the total number of TV shows in the Sonarr library.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getSeriesInfo = MediaActionMetadata(
        id = "get_series_info",
        displayName = "Get TV Show Info",
        description = "Gets detailed information about a specific Sonarr series by ID.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val searchSeries = MediaActionMetadata(
        id = "search_series",
        displayName = "Search TV Shows",
        description = "Searches Sonarr TV show results by title.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val addSeries = MediaActionMetadata(
        id = "add_series",
        displayName = "Add TV Show",
        description = "Adds a TV show to Sonarr using a TVDB ID, quality profile, and root folder.",
        safetyLevel = MediaActionSafetyLevel.CONFIRM_REQUIRED
    )

    val triggerSeriesSearch = MediaActionMetadata(
        id = "trigger_series_search",
        displayName = "Trigger TV Show Search",
        description = "Triggers a Sonarr search command for an existing series.",
        safetyLevel = MediaActionSafetyLevel.SAFE_WRITE
    )

    val refreshSeries = MediaActionMetadata(
        id = "refresh_series",
        displayName = "Refresh TV Shows",
        description = "Refreshes the Sonarr TV show library metadata cache.",
        safetyLevel = MediaActionSafetyLevel.SAFE_WRITE
    )

    val getDownloadQueue = MediaActionMetadata(
        id = "get_download_queue",
        displayName = "Get Download Queue",
        description = "Returns the current SABnzbd queue status.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getWantedCount = MediaActionMetadata(
        id = "get_wanted_count",
        displayName = "Get Wanted Count",
        description = "Returns counts for wanted/missing Radarr movies and Sonarr episodes.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getWantedEpisodes = MediaActionMetadata(
        id = "get_wanted_episodes",
        displayName = "Get Wanted Episodes",
        description = "Returns wanted/missing Sonarr episodes, optionally filtered by air date.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getSubtitleGapCount = MediaActionMetadata(
        id = "get_subtitle_gap_count",
        displayName = "Get Subtitle Gap Count",
        description = "Returns counts for movies and episodes missing subtitles in Bazarr.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val searchAllMissingSubtitles = MediaActionMetadata(
        id = "search_all_missing_subtitles",
        displayName = "Search All Missing Subtitles",
        description = "Triggers Bazarr subtitle searches for all currently wanted subtitle items.",
        safetyLevel = MediaActionSafetyLevel.SAFE_WRITE
    )

    val getSubtitleWantedList = MediaActionMetadata(
        id = "get_subtitle_wanted_list",
        displayName = "Get Subtitle Wanted List",
        description = "Returns Bazarr movie and episode items missing subtitles.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getServiceConfiguration = MediaActionMetadata(
        id = "get_service_configuration",
        displayName = "Get Service Configuration",
        description = "Reports which media services are configured without exposing secrets.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val getServerStatus = MediaActionMetadata(
        id = "get_server_status",
        displayName = "Get Server Status",
        description = "Returns Unraid server, array, and Docker container status.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )

    val testConnections = MediaActionMetadata(
        id = "test_connections",
        displayName = "Test Connections",
        description = "Tests all configured service connections.",
        safetyLevel = MediaActionSafetyLevel.READ_ONLY
    )
}

data class GetMovieCountRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getMovieCount
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetMovieInfoRequest(
    override val source: MediaActionSource,
    val movieId: Int?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getMovieInfo
    override val parameterSummary = mapOf("movieId" to movieId)
}

data class SearchMoviesRequest(
    override val source: MediaActionSource,
    val query: String?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.searchMovies
    override val parameterSummary = mapOf("query" to query)
}

data class AddMovieRequest(
    override val source: MediaActionSource,
    val tmdbId: Int?,
    val title: String?,
    val qualityProfileId: Int?,
    val rootFolderPath: String?,
    val monitored: Boolean,
    val searchAfterAdd: Boolean
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.addMovie
    override val parameterSummary = mapOf(
        "tmdbId" to tmdbId,
        "title" to title,
        "qualityProfileId" to qualityProfileId,
        "rootFolderPathSet" to !rootFolderPath.isNullOrBlank(),
        "monitored" to monitored,
        "searchAfterAdd" to searchAfterAdd
    )
}

data class TriggerMovieSearchRequest(
    override val source: MediaActionSource,
    val movieId: Int?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.triggerMovieSearch
    override val parameterSummary = mapOf("movieId" to movieId)
}

data class RefreshMoviesRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.refreshMovies
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetSeriesCountRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getSeriesCount
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetSeriesInfoRequest(
    override val source: MediaActionSource,
    val seriesId: Int?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getSeriesInfo
    override val parameterSummary = mapOf("seriesId" to seriesId)
}

data class SearchSeriesRequest(
    override val source: MediaActionSource,
    val query: String?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.searchSeries
    override val parameterSummary = mapOf("query" to query)
}

data class AddSeriesRequest(
    override val source: MediaActionSource,
    val tvdbId: Int?,
    val title: String?,
    val qualityProfileId: Int?,
    val rootFolderPath: String?,
    val monitored: Boolean,
    val searchAfterAdd: Boolean,
    val seriesType: String = "standard"
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.addSeries
    override val parameterSummary = mapOf(
        "tvdbId" to tvdbId,
        "title" to title,
        "qualityProfileId" to qualityProfileId,
        "rootFolderPathSet" to !rootFolderPath.isNullOrBlank(),
        "monitored" to monitored,
        "searchAfterAdd" to searchAfterAdd,
        "seriesType" to seriesType
    )
}

data class TriggerSeriesSearchRequest(
    override val source: MediaActionSource,
    val seriesId: Int?
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.triggerSeriesSearch
    override val parameterSummary = mapOf("seriesId" to seriesId)
}

data class RefreshSeriesRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.refreshSeries
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetDownloadQueueRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getDownloadQueue
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetWantedCountRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getWantedCount
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetWantedEpisodesRequest(
    override val source: MediaActionSource,
    val startDate: String? = null,
    val endDate: String? = null,
    val limit: Int = 20
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getWantedEpisodes
    override val parameterSummary = mapOf(
        "startDate" to startDate,
        "endDate" to endDate,
        "limit" to limit
    )
}

data class GetSubtitleGapCountRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getSubtitleGapCount
    override val parameterSummary = emptyMap<String, Any?>()
}

data class SearchAllMissingSubtitlesRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.searchAllMissingSubtitles
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetSubtitleWantedListRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getSubtitleWantedList
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetServiceConfigurationRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getServiceConfiguration
    override val parameterSummary = emptyMap<String, Any?>()
}

data class GetServerStatusRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.getServerStatus
    override val parameterSummary = emptyMap<String, Any?>()
}

data class TestConnectionsRequest(
    override val source: MediaActionSource
) : MediaActionRequest {
    override val metadata = MediaActionCatalog.testConnections
    override val parameterSummary = emptyMap<String, Any?>()
}
