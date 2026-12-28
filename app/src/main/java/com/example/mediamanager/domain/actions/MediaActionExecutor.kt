package com.example.mediamanager.domain.actions

import kotlinx.coroutines.CancellationException
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.util.Resource
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaActionExecutor @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val sabnzbdRepository: SabnzbdRepository,
    private val bazarrRepository: BazarrRepository,
    private val settingsRepository: SettingsRepository,
    private val tmdbRepository: TmdbRepository,
    private val unraidRepository: UnraidRepository,
    private val auditRepository: AutomationAuditRepository
) {
    suspend fun execute(request: MediaActionRequest): MediaActionResult {
        val result = try {
            when (request) {
                is GetMovieCountRequest -> getMovieCount(request)
                is GetMovieInfoRequest -> getMovieInfo(request)
                is SearchMoviesRequest -> searchMovies(request)
                is AddMovieRequest -> addMovie(request)
                is TriggerMovieSearchRequest -> triggerMovieSearch(request)
                is RefreshMoviesRequest -> refreshMovies(request)
                is GetSeriesCountRequest -> getSeriesCount(request)
                is GetSeriesInfoRequest -> getSeriesInfo(request)
                is SearchSeriesRequest -> searchSeries(request)
                is AddSeriesRequest -> addSeries(request)
                is TriggerSeriesSearchRequest -> triggerSeriesSearch(request)
                is RefreshSeriesRequest -> refreshSeries(request)
                is GetDownloadQueueRequest -> getDownloadQueue(request)
                is GetWantedCountRequest -> getWantedCount(request)
                is GetWantedEpisodesRequest -> getWantedEpisodes(request)
                is GetSubtitleGapCountRequest -> getSubtitleGapCount(request)
                is SearchAllMissingSubtitlesRequest -> searchAllMissingSubtitles(request)
                is GetSubtitleWantedListRequest -> getSubtitleWantedList(request)
                is GetServiceConfigurationRequest -> getServiceConfiguration(request)
                is GetServerStatusRequest -> getServerStatus(request)
                is TestConnectionsRequest -> testConnections(request)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            request.failure("Error: ${e.message ?: e::class.java.simpleName}")
        }

        auditRepository.record(request, result)
        return result
    }

    private suspend fun getMovieCount(request: GetMovieCountRequest): MediaActionResult {
        return when (val result = radarrRepository.getMovies()) {
            is Resource.Success -> {
                val count = result.data?.size ?: 0
                request.success("Found $count movies", count = count)
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get movies")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getMovieInfo(request: GetMovieInfoRequest): MediaActionResult {
        val movieId = request.movieId ?: return request.failure("Movie ID is required")
        return when (val result = radarrRepository.getMovieById(movieId)) {
            is Resource.Success -> {
                val movie = result.data ?: return request.failure("Movie not found")
                request.success(
                    message = "Found movie: ${movie.title}",
                    payload = mapOf(
                        "id" to movie.id,
                        "title" to movie.title,
                        "year" to movie.year,
                        "status" to movie.status,
                        "hasFile" to movie.hasFile,
                        "monitored" to movie.monitored,
                        "overview" to movie.overview
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get movie")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun searchMovies(request: SearchMoviesRequest): MediaActionResult {
        val query = request.query?.trim().orEmpty()
        if (query.isBlank()) return request.failure("Search query is required")

        return when (val result = radarrRepository.searchMovies(query)) {
            is Resource.Success -> {
                val movies = result.data.orEmpty()
                request.success(
                    message = "Found ${movies.size} movies",
                    count = movies.size,
                    searchResults = movies.take(10).map { movie ->
                        mapOf(
                            "id" to movie.id,
                            "tmdbId" to movie.tmdbId,
                            "title" to movie.title,
                            "year" to movie.year
                        )
                    }
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Search failed")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun addMovie(request: AddMovieRequest): MediaActionResult {
        val defaults = settingsRepository.getCurrentSettings().movieAddDefaults
        val tmdbId = request.tmdbId ?: return request.failure("TMDB ID is required")
        val title = request.title?.trim().orEmpty()
        if (title.isBlank()) return request.failure("Title is required")
        val qualityProfileId = request.qualityProfileId ?: defaults.qualityProfileId
            ?: return request.failure("Quality Profile ID is required; add a movie in the app once to save a default")
        val rootFolderPath = request.rootFolderPath?.trim().takeUnless { it.isNullOrBlank() }
            ?: defaults.rootFolderPath
        if (rootFolderPath.isBlank()) return request.failure("Root folder path is required")

        return when (val result = radarrRepository.addMovie(
            title = title,
            tmdbId = tmdbId,
            qualityProfileId = qualityProfileId,
            rootFolderPath = rootFolderPath,
            monitorMode = if (request.monitored) defaults.monitorMode else "none",
            minimumAvailability = defaults.minimumAvailability,
            searchForMovie = request.searchAfterAdd,
            addMethod = "manual",
            tags = defaults.tagIds
        )) {
            is Resource.Success -> {
                val movie = result.data
                request.success(
                    message = "Added movie: ${movie?.title ?: title}",
                    payload = mapOf(
                        "id" to movie?.id,
                        "title" to (movie?.title ?: title),
                        "year" to movie?.year,
                        "tmdbId" to tmdbId
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to add movie")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun triggerMovieSearch(request: TriggerMovieSearchRequest): MediaActionResult {
        val movieId = request.movieId ?: return request.failure("Movie ID is required")
        return when (val result = radarrRepository.searchMovie(movieId)) {
            is Resource.Success -> request.success("Search triggered for movie ID: $movieId")
            is Resource.Error -> request.failure(result.message ?: "Failed to trigger search")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun refreshMovies(request: RefreshMoviesRequest): MediaActionResult {
        return when (val result = radarrRepository.getMovies(forceRefresh = true)) {
            is Resource.Success -> request.success(
                message = "Movies refreshed successfully",
                count = result.data?.size ?: 0
            )
            is Resource.Error -> request.failure(result.message ?: "Failed to refresh movies")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getSeriesCount(request: GetSeriesCountRequest): MediaActionResult {
        return when (val result = sonarrRepository.getSeries()) {
            is Resource.Success -> {
                val count = result.data?.size ?: 0
                request.success("Found $count TV shows", count = count)
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get series")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getSeriesInfo(request: GetSeriesInfoRequest): MediaActionResult {
        val seriesId = request.seriesId ?: return request.failure("Series ID is required")
        return when (val result = sonarrRepository.getSeriesById(seriesId)) {
            is Resource.Success -> {
                val series = result.data ?: return request.failure("Series not found")
                request.success(
                    message = "Found series: ${series.title}",
                    payload = mapOf(
                        "id" to series.id,
                        "title" to series.title,
                        "year" to series.year,
                        "status" to series.status,
                        "network" to series.network,
                        "monitored" to series.monitored,
                        "episodeCount" to series.episodeCount,
                        "episodeFileCount" to series.episodeFileCount
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get series")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun searchSeries(request: SearchSeriesRequest): MediaActionResult {
        val query = request.query?.trim().orEmpty()
        if (query.isBlank()) return request.failure("Search query is required")

        return when (val result = sonarrRepository.searchSeries(query)) {
            is Resource.Success -> {
                val seriesList = result.data.orEmpty()
                request.success(
                    message = "Found ${seriesList.size} TV shows",
                    count = seriesList.size,
                    searchResults = seriesList.take(10).map { series ->
                        mapOf(
                            "id" to series.id,
                            "tvdbId" to series.tvdbId,
                            "title" to series.title,
                            "year" to series.year,
                            "network" to series.network
                        )
                    }
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Search failed")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun addSeries(request: AddSeriesRequest): MediaActionResult {
        val defaults = settingsRepository.getCurrentSettings().seriesAddDefaults
        val tvdbId = request.tvdbId ?: return request.failure("TVDB ID is required")
        val title = request.title?.trim().orEmpty()
        if (title.isBlank()) return request.failure("Title is required")
        val qualityProfileId = request.qualityProfileId ?: defaults.qualityProfileId
            ?: return request.failure("Quality Profile ID is required; add a series in the app once to save a default")
        val rootFolderPath = request.rootFolderPath?.trim().takeUnless { it.isNullOrBlank() }
            ?: defaults.rootFolderPath
        if (rootFolderPath.isBlank()) return request.failure("Root folder path is required")

        return when (val result = sonarrRepository.addSeries(
            title = title,
            tvdbId = tvdbId,
            qualityProfileId = qualityProfileId,
            rootFolderPath = rootFolderPath,
            monitorMode = if (request.monitored) defaults.monitorMode else "none",
            searchForMissingEpisodes = request.searchAfterAdd && request.monitored,
            searchForCutoffUnmetEpisodes = defaults.searchForCutoffUnmetEpisodes,
            seriesType = request.seriesType.ifBlank { defaults.seriesType },
            seasonFolder = defaults.seasonFolder,
            monitorNewItems = if (request.monitored) defaults.monitorNewItems else "none",
            tags = defaults.tagIds
        )) {
            is Resource.Success -> {
                val series = result.data
                request.success(
                    message = "Added series: ${series?.title ?: title}",
                    payload = mapOf(
                        "id" to series?.id,
                        "title" to (series?.title ?: title),
                        "year" to series?.year,
                        "tvdbId" to tvdbId
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to add series")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun triggerSeriesSearch(request: TriggerSeriesSearchRequest): MediaActionResult {
        val seriesId = request.seriesId ?: return request.failure("Series ID is required")
        return when (val result = sonarrRepository.searchSeriesCommand(seriesId)) {
            is Resource.Success -> request.success("Search triggered for series ID: $seriesId")
            is Resource.Error -> request.failure(result.message ?: "Failed to trigger search")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun refreshSeries(request: RefreshSeriesRequest): MediaActionResult {
        return when (val result = sonarrRepository.getSeries(forceRefresh = true)) {
            is Resource.Success -> request.success(
                message = "TV shows refreshed successfully",
                count = result.data?.size ?: 0
            )
            is Resource.Error -> request.failure(result.message ?: "Failed to refresh series")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getDownloadQueue(request: GetDownloadQueueRequest): MediaActionResult {
        return when (val result = sabnzbdRepository.getQueue()) {
            is Resource.Success -> {
                val queue = result.data
                request.success(
                    message = "Download queue retrieved",
                    count = queue?.downloads?.size ?: 0,
                    payload = mapOf(
                        "paused" to (queue?.isPaused ?: false),
                        "speed" to (queue?.speed ?: ""),
                        "sizeLeft" to (queue?.sizeLeft ?: ""),
                        "timeLeft" to (queue?.timeLeft ?: ""),
                        "downloadCount" to (queue?.downloads?.size ?: 0)
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get download queue")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getWantedCount(request: GetWantedCountRequest): MediaActionResult {
        val movieWanted = when (val result = radarrRepository.getWantedMissing()) {
            is Resource.Success -> result.data?.size ?: 0
            else -> 0
        }
        val episodeWanted = when (val result = sonarrRepository.getWantedMissing()) {
            is Resource.Success -> result.data?.size ?: 0
            else -> 0
        }
        val totalWanted = movieWanted + episodeWanted
        return request.success(
            message = "Wanted: $movieWanted movies, $episodeWanted episodes",
            count = totalWanted,
            payload = mapOf(
                "wantedMovies" to movieWanted,
                "wantedEpisodes" to episodeWanted,
                "total" to totalWanted
            )
        )
    }

    private suspend fun getWantedEpisodes(request: GetWantedEpisodesRequest): MediaActionResult {
        return when (val result = sonarrRepository.getWantedMissing()) {
            is Resource.Success -> {
                val startDate = request.startDate?.toLocalDateOrNull()
                val endDate = request.endDate?.toLocalDateOrNull()
                val items = result.data.orEmpty()
                    .filter { episode ->
                        val airDate = episode.airDate?.toLocalDateOrNull()
                        (startDate == null || airDate == null || !airDate.isBefore(startDate)) &&
                            (endDate == null || airDate == null || !airDate.isAfter(endDate))
                    }
                    .take(request.limit.coerceIn(1, 100))
                    .map { episode ->
                        mapOf(
                            "id" to episode.id,
                            "seriesId" to episode.seriesId,
                            "seriesTitle" to episode.seriesTitle,
                            "seasonNumber" to episode.seasonNumber,
                            "episodeNumber" to episode.episodeNumber,
                            "episodeTitle" to episode.episodeTitle,
                            "airDate" to episode.airDate,
                            "title" to episode.title
                        )
                    }

                request.success(
                    message = "Found ${items.size} wanted episodes",
                    count = items.size,
                    payload = mapOf("episodes" to items)
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get wanted episodes")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun getSubtitleGapCount(request: GetSubtitleGapCountRequest): MediaActionResult {
        return when (val result = bazarrRepository.getWantedCounts()) {
            is Resource.Success -> {
                val counts = result.data ?: return request.failure("No data returned")
                val total = counts.episodes + counts.movies
                request.success(
                    message = "Subtitle gaps: ${counts.movies} movies, ${counts.episodes} episodes",
                    count = total,
                    payload = mapOf(
                        "wantedMovies" to counts.movies,
                        "wantedEpisodes" to counts.episodes,
                        "total" to total
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get subtitle gap count")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun searchAllMissingSubtitles(request: SearchAllMissingSubtitlesRequest): MediaActionResult {
        val wantedMovies = when (val result = bazarrRepository.getWantedMovies()) {
            is Resource.Success -> result.data?.items.orEmpty()
            is Resource.Error -> return request.failure(result.message ?: "Failed to get wanted movies")
            is Resource.Loading -> return request.failure("Operation still loading")
        }
        val wantedEpisodes = when (val result = bazarrRepository.getWantedEpisodes()) {
            is Resource.Success -> result.data?.items.orEmpty()
            is Resource.Error -> return request.failure(result.message ?: "Failed to get wanted episodes")
            is Resource.Loading -> return request.failure("Operation still loading")
        }

        val movieIds = wantedMovies.map { it.radarrId }.distinct()
        val seriesIds = wantedEpisodes.map { it.sonarrSeriesId }.distinct()
        var searchedCount = 0

        movieIds.forEach { radarrId ->
            if (bazarrRepository.searchMissingMovieSubtitles(radarrId) is Resource.Success) searchedCount++
        }
        seriesIds.forEach { seriesId ->
            if (bazarrRepository.searchMissingSeriesSubtitles(seriesId) is Resource.Success) searchedCount++
        }

        return request.success(
            message = "Triggered subtitle search for $searchedCount items (${movieIds.size} movies, ${seriesIds.size} series)",
            count = searchedCount,
            payload = mapOf(
                "moviesSearched" to movieIds.size,
                "seriesSearched" to seriesIds.size,
                "totalSearched" to searchedCount
            )
        )
    }

    private suspend fun getSubtitleWantedList(request: GetSubtitleWantedListRequest): MediaActionResult {
        val allItems = mutableListOf<Map<String, Any?>>()

        when (val movies = bazarrRepository.getWantedMovies()) {
            is Resource.Success -> {
                movies.data?.items?.forEach { movie ->
                    allItems.add(
                        mapOf(
                            "type" to "movie",
                            "title" to movie.title,
                            "radarrId" to movie.radarrId,
                            "missingLanguages" to movie.missingSubtitles.map { it.name }
                        )
                    )
                }
            }
            is Resource.Error -> return request.failure(movies.message ?: "Failed to get wanted movies")
            is Resource.Loading -> return request.failure("Operation still loading")
        }

        when (val episodes = bazarrRepository.getWantedEpisodes()) {
            is Resource.Success -> {
                episodes.data?.items?.forEach { episode ->
                    allItems.add(
                        mapOf(
                            "type" to "episode",
                            "title" to episode.title,
                            "seriesTitle" to episode.seriesTitle,
                            "episodeNumber" to episode.episodeNumber,
                            "sonarrSeriesId" to episode.sonarrSeriesId,
                            "sonarrEpisodeId" to episode.sonarrEpisodeId,
                            "missingLanguages" to episode.missingSubtitles.map { it.name }
                        )
                    )
                }
            }
            is Resource.Error -> return request.failure(episodes.message ?: "Failed to get wanted episodes")
            is Resource.Loading -> return request.failure("Operation still loading")
        }

        return request.success(
            message = "Found ${allItems.size} items missing subtitles",
            count = allItems.size,
            payload = mapOf("items" to allItems)
        )
    }

    private suspend fun getServiceConfiguration(request: GetServiceConfigurationRequest): MediaActionResult {
        val settings = settingsRepository.getCurrentSettings()
        val services = mapOf(
            "radarr" to mapOf("configured" to settings.isRadarrConfigured, "lastConnected" to settings.radarrConnected),
            "sonarr" to mapOf("configured" to settings.isSonarrConfigured, "lastConnected" to settings.sonarrConnected),
            "sabnzbd" to mapOf("configured" to settings.isSabnzbdConfigured, "lastConnected" to settings.sabnzbdConnected),
            "bazarr" to mapOf("configured" to settings.isBazarrConfigured, "lastConnected" to settings.bazarrConnected),
            "tmdb" to mapOf("configured" to settings.isTmdbConfigured, "lastConnected" to settings.tmdbConnected),
            "unraid" to mapOf("configured" to settings.isUnraidConfigured, "lastConnected" to settings.unraidConnected)
        )

        return request.success(
            message = "Service configuration retrieved",
            count = services.values.count { it["configured"] == true },
            payload = services
        )
    }

    private suspend fun getServerStatus(request: GetServerStatusRequest): MediaActionResult {
        return when (val result = unraidRepository.getFullServerStatus()) {
            is Resource.Success -> {
                val status = result.data
                request.success(
                    message = "Server status retrieved",
                    count = status?.containers?.size ?: 0,
                    payload = mapOf(
                        "hostname" to status?.systemInfo?.hostname,
                        "version" to status?.systemInfo?.version,
                        "uptime" to status?.systemInfo?.uptimeFormatted,
                        "arrayState" to status?.array?.state?.name,
                        "arrayUsedPercent" to status?.array?.usedPercent,
                        "containerCount" to (status?.containers?.size ?: 0),
                        "runningContainers" to status?.containers.orEmpty().count { it.state.name == "RUNNING" },
                        "containers" to status?.containers.orEmpty().map { container ->
                            mapOf(
                                "id" to container.id,
                                "name" to container.name,
                                "image" to container.image,
                                "state" to container.state.name,
                                "status" to container.status,
                                "autoStart" to container.autoStart
                            )
                        }
                    )
                )
            }
            is Resource.Error -> request.failure(result.message ?: "Failed to get server status")
            is Resource.Loading -> request.failure("Operation still loading")
        }
    }

    private suspend fun testConnections(request: TestConnectionsRequest): MediaActionResult {
        val settings = settingsRepository.getCurrentSettings()
        val results = mutableMapOf<String, Boolean>()

        if (settings.isRadarrConfigured) {
            results["radarr"] = radarrRepository.testConnection(settings.radarrUrl, settings.radarrApiKey) is Resource.Success
        }
        if (settings.isSonarrConfigured) {
            results["sonarr"] = sonarrRepository.testConnection(settings.sonarrUrl, settings.sonarrApiKey) is Resource.Success
        }
        if (settings.isSabnzbdConfigured) {
            results["sabnzbd"] = sabnzbdRepository.testConnection(settings.sabnzbdUrl, settings.sabnzbdApiKey) is Resource.Success
        }
        if (settings.isBazarrConfigured) {
            results["bazarr"] = bazarrRepository.testConnection(settings.bazarrUrl, settings.bazarrApiKey) is Resource.Success
        }
        if (settings.isTmdbConfigured) {
            results["tmdb"] = tmdbRepository.testConnection(settings.tmdbToken) is Resource.Success
        }
        if (settings.isUnraidConfigured) {
            results["unraid"] = unraidRepository.testConnection(settings.unraidUrl, settings.unraidApiKey) is Resource.Success
        }

        val successCount = results.values.count { it }
        val totalCount = results.size
        return request.success(
            message = "Connected: $successCount/$totalCount services",
            count = successCount,
            payload = mapOf(
                "connections" to results,
                "allConnected" to (successCount == totalCount)
            )
        )
    }

    private fun MediaActionRequest.success(
        message: String,
        count: Int = 0,
        payload: Map<String, Any?> = emptyMap(),
        searchResults: List<Map<String, Any?>> = emptyList(),
        success: Boolean = true
    ): MediaActionResult {
        return MediaActionResult(
            metadata = metadata,
            source = source,
            success = success,
            message = message,
            count = count,
            payload = payload,
            searchResults = searchResults
        )
    }

    private fun MediaActionRequest.failure(message: String): MediaActionResult {
        return MediaActionResult(
            metadata = metadata,
            source = source,
            success = false,
            message = message
        )
    }

    private fun String.toLocalDateOrNull(): LocalDate? {
        return runCatching { LocalDate.parse(take(10)) }.getOrNull()
    }
}
