package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.dto.sonarr.SeriesDto
import kotlinx.coroutines.CancellationException
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.SonarrApiService
import com.example.mediamanager.data.remote.dto.sonarr.AddSeriesOptions
import com.example.mediamanager.data.remote.dto.sonarr.AddSeriesRequest
import com.example.mediamanager.data.remote.dto.sonarr.CommandRequest
import com.example.mediamanager.data.remote.dto.sonarr.EpisodeMonitorRequest
import com.example.mediamanager.data.remote.dto.sonarr.GrabReleaseRequest
import com.example.mediamanager.domain.mapper.toDomain
import com.example.mediamanager.domain.mapper.toCalendarDomain
import com.example.mediamanager.domain.mapper.toPage
import com.example.mediamanager.domain.mapper.toStatusLines
import com.example.mediamanager.domain.model.CommandResult
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ArrService
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ConfigKind
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.ArrHealthWarning
import com.example.mediamanager.domain.model.ArrUpdateStatus
import com.example.mediamanager.util.Constants
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.util.serviceCacheKey
import com.example.mediamanager.util.InMemoryCache
import com.example.mediamanager.util.Resource
import com.example.mediamanager.util.ensureTrailingSlash
import com.example.mediamanager.util.toApiError
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SonarrRepositoryImpl @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsDataStore: SettingsDataStore,
    snapshots: OfflineLibraryStore = OfflineLibraryStore(null, gson)
) : SonarrRepository {

    // Cache instances
    private val seriesListCache = LibraryCache<Series>(snapshots)
    private val seriesCache = InMemoryCache<Series>(Constants.Cache.LIBRARY_TTL_MS)
    private val qualityProfilesCache = InMemoryCache<List<QualityProfile>>(Constants.Cache.PROFILES_TTL_MS)
    private val rootFoldersCache = InMemoryCache<List<RootFolder>>(Constants.Cache.PROFILES_TTL_MS)
    private val episodesCache = InMemoryCache<List<Episode>>(EPISODES_TTL_MS)
    private val tagsCache = InMemoryCache<List<MediaTag>>(Constants.Cache.PROFILES_TTL_MS)
    private val manualImportResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)
    private val indexerResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)
    private val downloadClientResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)

    // Cached API service - recreated only when base URL changes
    @Volatile
    private var cachedService: Pair<String, SonarrApiService>? = null

    // Cache keys
    private object CacheKeys {
        const val SERIES_LIST = "sonarr:series"
        fun series(id: Int) = "sonarr:series:$id"
        fun allEpisodes(seriesId: Int) = "sonarr:episodes:all:$seriesId"
        const val QUALITY_PROFILES = "sonarr:qualityProfiles"
        const val ROOT_FOLDERS = "sonarr:rootFolders"
        const val TAGS = "sonarr:tags"
    }

    private fun buildApiService(normalizedUrl: String): SonarrApiService =
        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .callFactory(okHttpClient.forArr(normalizedUrl))
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(SonarrApiService::class.java)

    private fun createApiService(baseUrl: String): SonarrApiService {
        val normalizedUrl = baseUrl.trim().ensureTrailingSlash()
        cachedService?.let { (url, service) ->
            if (url == normalizedUrl) return service
        }
        val service = buildApiService(normalizedUrl)
        cachedService = normalizedUrl to service
        return service
    }

    private fun ApiSettings.cacheKey(resource: String) =
        serviceCacheKey(sonarrUrl, sonarrApiKey, resource)

    private suspend fun getSettings() = settingsDataStore.apiSettings.first()

    override suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean> {
        return try {
            if (baseUrl.isBlank() || apiKey.isBlank()) {
                return Resource.Error("URL and API key are required")
            }
            val apiService = buildApiService(baseUrl.trim().ensureTrailingSlash())
            val response = apiService.getSystemStatus(apiKey)
            if (response.isSuccessful) {
                Resource.Success(true)
            } else {
                Resource.Error(response.toApiError("Connection failed"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Connection failed: ${e.localizedMessage}")
        }
    }

    override suspend fun getSeries(forceRefresh: Boolean): Resource<List<Series>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val key = settings.cacheKey(CacheKeys.SERIES_LIST)
            fetchLibrary(
                "Sonarr", key, seriesListCache, forceRefresh, Array<SeriesDto>::class.java,
                request = { createApiService(settings.sonarrUrl).getSeries(settings.sonarrApiKey) }
            ) { it.toDomain(settings.sonarrUrl) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch series: ${e.localizedMessage}")
        }
    }

    override suspend fun getCalendarEpisodes(start: String, end: String): Resource<List<SonarrCalendarEpisode>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            val response = createApiService(settings.sonarrUrl).getCalendar(
                start,
                end,
                includeSeries = true,
                apiKey = settings.sonarrApiKey
            )
            if (response.isSuccessful) {
                Resource.Success(response.body()?.map { it.toCalendarDomain(settings.sonarrUrl) }.orEmpty())
            } else {
                Resource.Error(response.toApiError("Failed to fetch Sonarr calendar"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Sonarr calendar: ${e.localizedMessage}")
        }
    }

    override suspend fun getSeriesById(id: Int, forceRefresh: Boolean): Resource<Series> {
        return try {
            val settings = getSettings()
            val cacheKey = settings.cacheKey(CacheKeys.series(id))
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                seriesCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getSeriesById(id, settings.sonarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    val series = it.toDomain(settings.sonarrUrl)
                    // Store in cache
                    seriesCache.put(cacheKey, series)
                    Resource.Success(series)
                } ?: Resource.Error("Series not found")
            } else {
                Resource.Error(response.toApiError("Failed to fetch series"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch series: ${e.localizedMessage}")
        }
    }

    override suspend fun searchSeries(term: String): Resource<List<Series>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.lookupSeries(term, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val series = response.body()?.map { it.toDomain(settings.sonarrUrl) } ?: emptyList()
                Resource.Success(series)
            } else {
                Resource.Error(response.toApiError("Search failed"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Search failed: ${e.localizedMessage}")
        }
    }

    override suspend fun addSeries(
        title: String,
        tvdbId: Int,
        qualityProfileId: Int,
        rootFolderPath: String,
        monitorMode: String,
        searchForMissingEpisodes: Boolean,
        searchForCutoffUnmetEpisodes: Boolean,
        seriesType: String,
        seasonFolder: Boolean,
        monitorNewItems: String,
        tags: List<Int>,
        monitored: Boolean?
    ): Resource<Series> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val isSeriesMonitored = monitored ?: (monitorMode != "none")
            val request = AddSeriesRequest(
                title = title,
                tvdbId = tvdbId,
                qualityProfileId = qualityProfileId,
                rootFolderPath = rootFolderPath,
                seriesType = seriesType,
                seasonFolder = seasonFolder,
                monitored = isSeriesMonitored,
                monitorNewItems = monitorNewItems,
                tags = tags,
                addOptions = AddSeriesOptions(
                    monitor = monitorMode,
                    searchForMissingEpisodes = searchForMissingEpisodes,
                    searchForCutoffUnmetEpisodes = searchForCutoffUnmetEpisodes
                )
            )
            val response = apiService.addSeries(request, settings.sonarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    // Invalidate series list cache
                    seriesListCache.invalidate(settings.cacheKey(CacheKeys.SERIES_LIST))
                    Resource.Success(it.toDomain(settings.sonarrUrl))
                } ?: Resource.Error("Failed to add series")
            } else {
                Resource.Error(response.toApiError("Failed to add series"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to add series: ${e.localizedMessage}")
        }
    }

    override suspend fun updateSeries(series: Series, moveFiles: Boolean): Resource<Series> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            // First get the current series to preserve all fields
            val currentResponse = apiService.getSeriesById(series.id, settings.sonarrApiKey)
            val currentDto = currentResponse.body()
            if (!currentResponse.isSuccessful || currentDto == null) {
                return Resource.Error("Failed to fetch current series")
            }
            val updatedDto = currentDto.copy(
                monitored = series.monitored,
                qualityProfileId = series.qualityProfileId,
                rootFolderPath = series.rootFolderPath,
                seriesType = series.seriesType,
                seasonFolder = series.seasonFolder,
                monitorNewItems = series.monitorNewItems,
                tags = series.tags
            )
            val response = apiService.updateSeries(
                series.id,
                updatedDto,
                settings.sonarrApiKey,
                moveFiles = moveFiles
            )
            if (response.isSuccessful) {
                response.body()?.let {
                    // Invalidate caches
                    invalidateSeries(settings, listOf(series.id))
                    Resource.Success(it.toDomain(settings.sonarrUrl))
                } ?: Resource.Error("Failed to update series")
            } else {
                Resource.Error(response.toApiError("Failed to update series"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to update series: ${e.localizedMessage}")
        }
    }

    override suspend fun deleteSeries(id: Int, deleteFiles: Boolean, addImportExclusion: Boolean): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.deleteSeries(id, deleteFiles, addImportExclusion, settings.sonarrApiKey)
            if (response.isSuccessful) {
                // Invalidate caches
                invalidateSeries(settings, listOf(id))
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to delete series"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to delete series: ${e.localizedMessage}")
        }
    }

    override suspend fun getQualityProfiles(forceRefresh: Boolean): Resource<List<QualityProfile>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                qualityProfilesCache.get(settings.cacheKey(CacheKeys.QUALITY_PROFILES))?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getQualityProfiles(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val profiles = response.body()?.map { it.toDomain() } ?: emptyList()
                // Store in cache
                qualityProfilesCache.put(settings.cacheKey(CacheKeys.QUALITY_PROFILES), profiles)
                Resource.Success(profiles)
            } else {
                Resource.Error(response.toApiError("Failed to fetch quality profiles"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch quality profiles: ${e.localizedMessage}")
        }
    }

    override suspend fun getRootFolders(forceRefresh: Boolean): Resource<List<RootFolder>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                rootFoldersCache.get(settings.cacheKey(CacheKeys.ROOT_FOLDERS))?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getRootFolders(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val folders = response.body()?.map { it.toDomain() } ?: emptyList()
                // Store in cache
                rootFoldersCache.put(settings.cacheKey(CacheKeys.ROOT_FOLDERS), folders)
                Resource.Success(folders)
            } else {
                Resource.Error(response.toApiError("Failed to fetch root folders"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch root folders: ${e.localizedMessage}")
        }
    }

    override suspend fun getTags(forceRefresh: Boolean): Resource<List<MediaTag>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            if (!forceRefresh) {
                tagsCache.get(settings.cacheKey(CacheKeys.TAGS))?.let { return Resource.Success(it) }
            }
            val response = createApiService(settings.sonarrUrl).getTags(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val tags = response.body()?.map { it.toDomain() } ?: emptyList()
                tagsCache.put(settings.cacheKey(CacheKeys.TAGS), tags)
                Resource.Success(tags)
            } else {
                Resource.Error(response.toApiError("Failed to fetch tags"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch tags: ${e.localizedMessage}")
        }
    }

    override suspend fun getQueueItems(): Resource<List<ArrQueueItem>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            val response = createApiService(settings.sonarrUrl).getQueue(settings.sonarrApiKey, pageSize = 1000)
            if (response.isSuccessful) {
                Resource.Success(response.body()?.records.orEmpty().map { item ->
                    ArrQueueItem(
                        id = item.id,
                        service = "Sonarr",
                        title = item.title.orEmpty(),
                        status = item.status.orEmpty(),
                        trackedStatus = item.trackedDownloadStatus.orEmpty(),
                        size = item.size ?: 0L,
                        sizeLeft = item.sizeleft ?: 0L,
                        timeLeft = item.timeleft.orEmpty(),
                        seriesId = item.seriesId,
                        episodeId = item.episodeId,
                        trackedState = item.trackedDownloadState.orEmpty(),
                        statusMessages = item.statusMessages.toStatusLines(),
                        errorMessage = item.errorMessage?.takeIf { it.isNotBlank() }
                    )
                })
            } else Resource.Error(response.toApiError("Failed to fetch Sonarr queue"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Sonarr queue: ${e.localizedMessage}")
        }
    }

    override suspend fun removeQueueItem(id: Int, blocklist: Boolean): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            val response = createApiService(settings.sonarrUrl).removeQueueItem(
                id = id,
                removeFromClient = true,
                blocklist = blocklist,
                skipRedownload = false,
                apiKey = settings.sonarrApiKey
            )
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(response.toApiError("Failed to remove Sonarr queue item"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to remove Sonarr queue item: ${e.localizedMessage}")
        }
    }

    // Episode management
    override suspend fun getEpisodesBySeason(seriesId: Int, seasonNumber: Int): Resource<List<Episode>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getEpisodesBySeason(seriesId, seasonNumber, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val episodes = response.body()?.map { it.toDomain() } ?: emptyList()
                Resource.Success(episodes)
            } else {
                Resource.Error(response.toApiError("Failed to fetch episodes"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch episodes: ${e.localizedMessage}")
        }
    }

    override suspend fun updateEpisodeMonitored(episodeId: Int, monitored: Boolean): Resource<Episode> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val request = EpisodeMonitorRequest(listOf(episodeId), monitored)
            val response = apiService.updateEpisodeMonitoredBulk(request, settings.sonarrApiKey)
            if (response.isSuccessful) {
                response.body()?.firstOrNull()?.let {
                    val episode = it.toDomain()
                    episodesCache.invalidate(settings.cacheKey(CacheKeys.allEpisodes(episode.seriesId)))
                    Resource.Success(episode)
                } ?: Resource.Error("No episode returned")
            } else {
                Resource.Error(response.toApiError("Failed to update episode"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to update episode: ${e.localizedMessage}")
        }
    }

    override suspend fun updateSeasonMonitored(seriesId: Int, seasonNumber: Int, monitored: Boolean): Resource<List<Episode>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            // First get all episodes for this season
            val episodesResponse = apiService.getEpisodesBySeason(seriesId, seasonNumber, settings.sonarrApiKey)
            if (!episodesResponse.isSuccessful) {
                return Resource.Error("Failed to fetch episodes: ${episodesResponse.code()}")
            }
            val episodeIds = episodesResponse.body()?.map { it.id } ?: emptyList()
            if (episodeIds.isEmpty()) {
                return Resource.Success(emptyList())
            }
            // Bulk update monitored status
            val request = EpisodeMonitorRequest(episodeIds, monitored)
            val response = apiService.updateEpisodeMonitoredBulk(request, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val episodes = response.body()?.map { it.toDomain() } ?: emptyList()
                episodesCache.invalidate(settings.cacheKey(CacheKeys.allEpisodes(seriesId)))
                Resource.Success(episodes)
            } else {
                Resource.Error(response.toApiError("Failed to update season"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to update season: ${e.localizedMessage}")
        }
    }

    // Episode file management
    override suspend fun deleteEpisodeFile(episodeFileId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.deleteEpisodeFile(episodeFileId, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val scope = settings.cacheKey("")
                seriesListCache.invalidate(scope + CacheKeys.SERIES_LIST)
                seriesCache.invalidateByPrefix(scope)
                episodesCache.invalidateByPrefix(scope)
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to delete episode file"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to delete episode file: ${e.localizedMessage}")
        }
    }

    // ===== Library file management & bulk editing =====

    private suspend fun <T> sonarrCall(failure: String, block: suspend (ApiSettings, SonarrApiService) -> Resource<T>): Resource<T> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            block(settings, createApiService(settings.sonarrUrl))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("$failure: ${e.localizedMessage}")
        }
    }

    private suspend fun invalidateSeries(settings: ApiSettings, ids: List<Int>) {
        val scope = settings.cacheKey("")
        seriesListCache.invalidate(scope + CacheKeys.SERIES_LIST)
        ids.forEach {
            seriesCache.invalidate(scope + CacheKeys.series(it))
            episodesCache.invalidate(scope + CacheKeys.allEpisodes(it))
        }
    }

    override suspend fun getAllEpisodes(seriesId: Int): Resource<List<Episode>> =
        sonarrCall("Failed to fetch episodes") { settings, api ->
            val cacheKey = settings.cacheKey(CacheKeys.allEpisodes(seriesId))
            episodesCache.get(cacheKey)?.let { return@sonarrCall Resource.Success(it) }
            val response = api.getEpisodes(seriesId, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val episodes = response.body().orEmpty().map { it.toDomain() }
                episodesCache.put(cacheKey, episodes)
                Resource.Success(episodes)
            } else Resource.Error(response.toApiError("Failed to fetch episodes"))
        }

    override suspend fun getEpisodeFiles(seriesId: Int): Resource<List<com.example.mediamanager.domain.model.EpisodeFile>> =
        sonarrCall("Failed to fetch episode files") { settings, api ->
            val response = api.getEpisodeFiles(seriesId, settings.sonarrApiKey)
            if (response.isSuccessful) Resource.Success(response.body().orEmpty().mapNotNull(ArrLibraryJson::episodeFile))
            else Resource.Error(response.toApiError("Failed to fetch episode files"))
        }

    override suspend fun getEpisodeFileIdentity(fileId: Int): Resource<com.example.mediamanager.domain.model.MediaFileIdentity> =
        sonarrCall("Failed to verify episode file") { settings, api ->
            val response = api.getEpisodeFileById(fileId, settings.sonarrApiKey)
            val identity = response.body()?.let(ArrLibraryJson::identity)
            when {
                !response.isSuccessful -> Resource.Error(response.toApiError("Failed to verify episode file"))
                identity == null -> Resource.Error("Sonarr returned an unreadable episode file")
                else -> Resource.Success(identity)
            }
        }

    override suspend fun getSeriesDownloadHistory(seriesId: Int): Resource<List<com.example.mediamanager.domain.model.MediaDownloadHistory>> =
        sonarrCall("Failed to fetch download history") { settings, api ->
            val response = api.getSeriesHistoryRecords(seriesId, settings.sonarrApiKey)
            if (response.isSuccessful) Resource.Success(response.body().orEmpty().mapNotNull(ArrLibraryJson::history))
            else Resource.Error(response.toApiError("Failed to fetch download history"))
        }

    override suspend fun markHistoryFailed(historyId: Int): Resource<Unit> =
        sonarrCall("Failed to mark release failed") { settings, api ->
            val response = api.markHistoryFailed(historyId, settings.sonarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(response.toApiError("Failed to mark release failed"))
        }

    override suspend fun editSeries(ids: List<Int>, monitored: Boolean?, qualityProfileId: Int?): Resource<Unit> {
        if (ids.isEmpty()) return Resource.Success(Unit)
        return sonarrCall("Failed to update series") { settings, api ->
            val body = ArrLibraryJson.editorBody(
                "seriesIds", ids,
                mapOf("moveFiles" to false, "monitored" to monitored, "qualityProfileId" to qualityProfileId)
            )
            val response = api.editSeriesBulk(body, settings.sonarrApiKey)
            if (response.isSuccessful) {
                invalidateSeries(settings, ids)
                Resource.Success(Unit)
            } else Resource.Error(response.toApiError("Failed to update series"))
        }
    }

    override suspend fun deleteSeriesBulk(ids: List<Int>, deleteFiles: Boolean, addImportExclusion: Boolean): Resource<Unit> {
        if (ids.isEmpty()) return Resource.Success(Unit)
        return sonarrCall("Failed to delete series") { settings, api ->
            val body = ArrLibraryJson.editorBody(
                "seriesIds", ids,
                mapOf("deleteFiles" to deleteFiles, "addImportListExclusion" to addImportExclusion)
            )
            val response = api.deleteSeriesBulk(body, settings.sonarrApiKey)
            if (response.isSuccessful) {
                invalidateSeries(settings, ids)
                Resource.Success(Unit)
            } else Resource.Error(response.toApiError("Failed to delete series"))
        }
    }

    // Manual search / releases
    override suspend fun getReleasesForEpisode(episodeId: Int): Resource<List<com.example.mediamanager.domain.model.MovieRelease>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getReleasesForEpisode(episodeId, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val releases = response.body()?.map { it.toDomain() } ?: emptyList()
                Resource.Success(releases)
            } else {
                Resource.Error(response.toApiError("Failed to fetch releases"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch releases: ${e.localizedMessage}")
        }
    }

    override suspend fun grabRelease(guid: String, indexerId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val request = GrabReleaseRequest(guid = guid, indexerId = indexerId)
            val response = apiService.grabRelease(request, settings.sonarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to grab release"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to grab release: ${e.localizedMessage}")
        }
    }

    // Commands
    override suspend fun searchSeriesCommand(seriesId: Int): Resource<CommandResult> {
        return executeCommand(CommandRequest(name = "SeriesSearch", seriesId = seriesId))
    }

    override suspend fun searchSeasonCommand(seriesId: Int, seasonNumber: Int): Resource<CommandResult> {
        return executeCommand(CommandRequest(name = "SeasonSearch", seriesId = seriesId, seasonNumber = seasonNumber))
    }

    override suspend fun searchEpisodeCommand(episodeIds: List<Int>): Resource<CommandResult> {
        return executeCommand(CommandRequest(name = "EpisodeSearch", episodeIds = episodeIds))
    }

    override suspend fun refreshSeriesCommand(seriesId: Int): Resource<CommandResult> {
        return executeCommand(CommandRequest(name = "RefreshSeries", seriesId = seriesId), invalidateSeriesId = seriesId)
    }

    override suspend fun renameSeriesCommand(seriesId: Int): Resource<CommandResult> {
        return executeCommand(CommandRequest(name = "RenameSeries", seriesId = seriesId), invalidateSeriesId = seriesId)
    }

    private suspend fun executeCommand(
        command: CommandRequest,
        invalidateSeriesId: Int? = null
    ): Resource<CommandResult> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.executeCommand(command, settings.sonarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    if (invalidateSeriesId != null) {
                        invalidateSeries(settings, listOf(invalidateSeriesId))
                    }
                    Resource.Success(it.toDomain())
                } ?: Resource.Error("No response returned")
            } else {
                Resource.Error(response.toApiError("Command failed"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Command failed: ${e.localizedMessage}")
        }
    }

    // Quality profile update
    override suspend fun updateSeriesQualityProfile(seriesId: Int, qualityProfileId: Int): Resource<Series> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val currentResponse = apiService.getSeriesById(seriesId, settings.sonarrApiKey)
            val currentDto = currentResponse.body()
            if (!currentResponse.isSuccessful || currentDto == null) {
                return Resource.Error("Failed to fetch current series")
            }
            val updatedDto = currentDto.copy(qualityProfileId = qualityProfileId)
            val response = apiService.updateSeries(seriesId, updatedDto, settings.sonarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    // Invalidate caches
                    seriesCache.invalidate(settings.cacheKey(CacheKeys.series(seriesId)))
                    seriesListCache.invalidate(settings.cacheKey(CacheKeys.SERIES_LIST))
                    Resource.Success(it.toDomain(settings.sonarrUrl))
                } ?: Resource.Error("Failed to update series")
            } else {
                Resource.Error(response.toApiError("Failed to update series"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to update series: ${e.localizedMessage}")
        }
    }

    // Wanted/Missing
    override suspend fun getWantedMissing(): Resource<List<WantedItem.Episode>> {
        val settings = getSettings()
        return arrRequest("Sonarr", settings.isSonarrConfigured, "Failed to fetch wanted episodes") {
            val apiService = createApiService(settings.sonarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                val body = apiService.getWantedMissing(settings.sonarrApiKey, page = page, pageSize = size)
                    .bodyOrThrow("Failed to fetch wanted episodes")
                com.example.mediamanager.data.remote.ArrPage(body.page, body.pageSize, body.totalRecords,
                    body.records.orEmpty().map { it.toDomain(settings.sonarrUrl) })
            }
        }
    }

    override suspend fun getWantedCutoff(): Resource<List<WantedItem.Episode>> {
        val settings = getSettings()
        return arrRequest("Sonarr", settings.isSonarrConfigured, "Failed to fetch cutoff-unmet episodes") {
            val apiService = createApiService(settings.sonarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                val body = apiService.getWantedCutoff(settings.sonarrApiKey, page, size)
                    .bodyOrThrow("Failed to fetch cutoff-unmet episodes")
                com.example.mediamanager.data.remote.ArrPage(body.page, body.pageSize, body.totalRecords,
                    body.records.orEmpty().map {
                        it.toDomain(settings.sonarrUrl).copy(kind = com.example.mediamanager.domain.model.WantedKind.CUTOFF_UNMET)
                    })
            }
        }
    }

    // Troubleshooting
    override suspend fun getLogs(limit: Int): Resource<List<LogRecord>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getLogs(settings.sonarrApiKey, pageSize = limit)
            if (response.isSuccessful) {
                val logs = response.body()?.records?.map { it.toDomain() } ?: emptyList()
                Resource.Success(logs)
            } else {
                Resource.Error(response.toApiError("Failed to fetch logs"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch logs: ${e.localizedMessage}")
        }
    }

    override suspend fun getBackups(): Resource<List<ServiceBackup>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.getBackups(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val backups = response.body()?.map { it.toDomain() } ?: emptyList()
                Resource.Success(backups)
            } else {
                Resource.Error(response.toApiError("Failed to fetch backups"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch backups: ${e.localizedMessage}")
        }
    }

    override suspend fun restoreBackup(id: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) {
                return Resource.Error("Sonarr is not configured")
            }
            val apiService = createApiService(settings.sonarrUrl)
            val response = apiService.restoreBackup(id, settings.sonarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to restore backup"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to restore backup: ${e.localizedMessage}")
        }
    }

    override suspend fun getManualImports(folder: String): Resource<List<ManualImportItem>> {
        return try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
        if (folder.isBlank()) return Resource.Error("Enter a folder to scan")
        val response = createApiService(settings.sonarrUrl)
            .getManualImports(folder, apiKey = settings.sonarrApiKey)
        if (!response.isSuccessful) return Resource.Error(response.toApiError("Failed to scan folder"))
        val scope = settings.cacheKey("")
        manualImportResources.invalidateByPrefix(scope)
        Resource.Success(response.body().orEmpty().map { json ->
            val path = json.string("path")
            manualImportResources.put(scope + path, json.deepCopy())
            json.toManualImport()
        })
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to scan folder: ${e.localizedMessage}")
        }
    }

    override suspend fun importManually(paths: List<String>): Resource<Unit> {
        return try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
        val scope = settings.cacheKey("")
        val resources = paths.map { manualImportResources.get(scope + it)
            ?: return Resource.Error("Scan the folder again before importing") }.map { item ->
            item.deepCopy().apply { addProperty("replaceExistingFiles", true) }
        }
        if (resources.isEmpty()) return Resource.Error("Select at least one matched file")
        val response = createApiService(settings.sonarrUrl).importManually(resources, settings.sonarrApiKey)
        if (response.isSuccessful) Resource.Success(Unit)
        else Resource.Error(response.toApiError("Manual import failed"))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Manual import failed: ${e.localizedMessage}")
        }
    }

    override suspend fun getIndexers(): Resource<List<ArrServiceConfig>> = getConfigs(ConfigKind.INDEXER)
    override suspend fun getDownloadClients(): Resource<List<ArrServiceConfig>> = getConfigs(ConfigKind.DOWNLOAD_CLIENT)

    private suspend fun getConfigs(kind: ConfigKind): Resource<List<ArrServiceConfig>> {
        return try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
        val response = if (kind == ConfigKind.INDEXER) {
            createApiService(settings.sonarrUrl).getIndexers(settings.sonarrApiKey)
        } else {
            createApiService(settings.sonarrUrl).getDownloadClients(settings.sonarrApiKey)
        }
        if (!response.isSuccessful) return Resource.Error(response.toApiError("Failed to fetch configuration"))
        val target = if (kind == ConfigKind.INDEXER) indexerResources else downloadClientResources
        val scope = settings.cacheKey("")
        target.invalidateByPrefix(scope)
        Resource.Success(response.body().orEmpty().mapNotNull { json ->
            val id = json.int("id") ?: return@mapNotNull null
            target.put(scope + id.toString(), json.deepCopy())
            json.toConfig(kind, id)
        })
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to fetch configuration: ${e.localizedMessage}")
        }
    }

    override suspend fun updateIndexer(id: Int, enabled: Boolean, priority: Int): Resource<Unit> =
        updateConfig(ConfigKind.INDEXER, id, enabled, priority)

    override suspend fun updateDownloadClient(id: Int, enabled: Boolean, priority: Int): Resource<Unit> =
        updateConfig(ConfigKind.DOWNLOAD_CLIENT, id, enabled, priority)

    private suspend fun updateConfig(kind: ConfigKind, id: Int, enabled: Boolean, priority: Int): Resource<Unit> {
        return try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
        val target = if (kind == ConfigKind.INDEXER) indexerResources else downloadClientResources
        val cacheKey = settings.cacheKey(id.toString())
        val json = target.get(cacheKey)?.deepCopy() ?: return Resource.Error("Refresh configuration before editing")
        json.addProperty("enable", enabled)
        json.addProperty("priority", priority.coerceAtLeast(1))
        val wasEnabled = json.bool("enableRss") || json.bool("enableAutomaticSearch") || json.bool("enableInteractiveSearch")
        if (kind == ConfigKind.INDEXER && enabled != wasEnabled) {
            json.addProperty("enableRss", enabled)
            json.addProperty("enableAutomaticSearch", enabled)
            json.addProperty("enableInteractiveSearch", enabled)
        }
        val response = if (kind == ConfigKind.INDEXER) {
            createApiService(settings.sonarrUrl).updateIndexer(id, json, settings.sonarrApiKey)
        } else {
            createApiService(settings.sonarrUrl).updateDownloadClient(id, json, settings.sonarrApiKey)
        }
        if (response.isSuccessful) {
            response.body()?.let { target.put(cacheKey, it.deepCopy()) }
            Resource.Success(Unit)
        } else Resource.Error(response.toApiError("Failed to update configuration"))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to update configuration: ${e.localizedMessage}")
        }
    }

    override suspend fun testAllIndexers(): Resource<Unit> = try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) Resource.Error("Sonarr is not configured")
        else {
            val response = createApiService(settings.sonarrUrl).testAllIndexers(settings.sonarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit) else Resource.Error(response.toApiError("Indexer test failed"))
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Indexer test failed: ${e.localizedMessage}")
    }

    override suspend fun testAllDownloadClients(): Resource<Unit> = try {
        val settings = getSettings()
        if (!settings.isSonarrConfigured) Resource.Error("Sonarr is not configured")
        else {
            val response = createApiService(settings.sonarrUrl).testAllDownloadClients(settings.sonarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit) else Resource.Error(response.toApiError("Download client test failed"))
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Download client test failed: ${e.localizedMessage}")
    }

    override suspend fun getHealthWarnings(): Resource<List<ArrHealthWarning>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            val response = createApiService(settings.sonarrUrl).getHealth(settings.sonarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(response.body().orEmpty().map { item ->
                    ArrHealthWarning(
                        source = item.string("source").ifBlank { "Sonarr" },
                        type = item.string("type").ifBlank { "warning" },
                        message = item.string("message").ifBlank { "Sonarr reported a health warning." }
                    )
                })
            } else Resource.Error(response.toApiError("Failed to fetch Sonarr health"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Sonarr health: ${e.localizedMessage}")
        }
    }

    override suspend fun getUpdateStatus(): Resource<ArrUpdateStatus> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return Resource.Error("Sonarr is not configured")
            val api = createApiService(settings.sonarrUrl)
            val (statusResponse, updatesResponse) = coroutineScope {
                val statusDeferred = async { api.getSystemStatus(settings.sonarrApiKey) }
                val updatesDeferred = async { api.getUpdates(settings.sonarrApiKey) }
                statusDeferred.await() to updatesDeferred.await()
            }
            if (!statusResponse.isSuccessful) {
                Resource.Error(statusResponse.toApiError("Failed to fetch Sonarr version"))
            } else if (!updatesResponse.isSuccessful) {
                Resource.Error(updatesResponse.toApiError("Failed to fetch Sonarr updates"))
            } else {
                val current = statusResponse.body()?.version.orEmpty()
                val available = updatesResponse.body().orEmpty().firstOrNull { update ->
                    update.bool("installable") || (update.bool("latest") && !update.bool("installed"))
                }?.string("version")
                Resource.Success(ArrUpdateStatus("Sonarr", current, available))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Sonarr updates: ${e.localizedMessage}")
        }
    }

    private fun JsonObject.toManualImport(): ManualImportItem {
        val series = objectOrNull("series")
        val episodes = arrayOrNull("episodes")
        val qualityName = objectOrNull("quality")?.objectOrNull("quality")?.string("name").orEmpty()
        return ManualImportItem(
            service = ArrService.SONARR,
            path = string("path"),
            name = string("name").ifBlank { string("relativePath").ifBlank { string("path").substringAfterLast('/') } },
            size = long("size") ?: 0L,
            mediaId = int("seriesId") ?: series?.int("id"),
            mediaTitle = series?.string("title").orEmpty(),
            seasonNumber = episodes?.firstOrNull()?.takeIf { it.isJsonObject }
                ?.asJsonObject?.int("seasonNumber"),
            episodeNumbers = episodes?.mapNotNull { value ->
                value.takeIf { it.isJsonObject }?.asJsonObject?.int("episodeNumber")
            }.orEmpty(),
            quality = qualityName,
            rejections = stringList("rejections")
        )
    }

    private fun JsonObject.toConfig(kind: ConfigKind, id: Int) = ArrServiceConfig(
        service = ArrService.SONARR,
        kind = kind,
        id = id,
        name = string("name").ifBlank { string("implementationName") },
        implementation = string("implementation"),
        protocol = string("protocol"),
        enabled = if (kind == ConfigKind.INDEXER) {
            bool("enableRss") || bool("enableAutomaticSearch") || bool("enableInteractiveSearch")
        } else bool("enable", true),
        priority = int("priority") ?: 1,
        supportsRss = bool("enableRss"),
        supportsAutomaticSearch = bool("enableAutomaticSearch"),
        supportsInteractiveSearch = bool("enableInteractiveSearch")
    )

    private fun JsonObject.objectOrNull(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.arrayOrNull(key: String): JsonArray? =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray
    private fun JsonObject.string(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
    private fun JsonObject.int(key: String): Int? =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
    private fun JsonObject.long(key: String): Long? =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asLong }.getOrNull() }
    private fun JsonObject.bool(key: String, default: Boolean = false): Boolean =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asBoolean }.getOrNull() } ?: default
    private fun JsonObject.stringList(key: String): List<String> =
        arrayOrNull(key)?.mapNotNull { value ->
            when {
                value.isJsonPrimitive -> value.asString
                value.isJsonObject -> value.asJsonObject.string("reason").ifBlank { null }
                else -> null
            }
        }.orEmpty()

    // Downloads activity
    override suspend fun getActivityHistory(pageSize: Int): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>> {
        val settings = getSettings()
        return arrRequest("Sonarr", settings.isSonarrConfigured, "Failed to fetch Sonarr history") {
            createApiService(settings.sonarrUrl)
                .getActivityHistory(settings.sonarrApiKey, pageSize = pageSize)
                .bodyOrThrow("Failed to fetch Sonarr history")
                .toPage("Sonarr").records
        }
    }

    override suspend fun getBlocklist(): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>> {
        val settings = getSettings()
        return arrRequest("Sonarr", settings.isSonarrConfigured, "Failed to fetch Sonarr blocklist") {
            val api = createApiService(settings.sonarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                api.getBlocklist(settings.sonarrApiKey, page = page, pageSize = size)
                    .bodyOrThrow("Failed to fetch Sonarr blocklist").toPage("Sonarr")
            }
        }
    }

    override suspend fun deleteBlocklistItem(id: Int): Resource<Unit> {
        val settings = getSettings()
        return arrRequest("Sonarr", settings.isSonarrConfigured, "Failed to remove blocklist item") {
            createApiService(settings.sonarrUrl).deleteBlocklistItem(id, settings.sonarrApiKey)
                .ensureSuccess("Failed to remove blocklist item")
        }
    }

    private companion object {
        const val EPISODES_TTL_MS = 60_000L
    }
}
