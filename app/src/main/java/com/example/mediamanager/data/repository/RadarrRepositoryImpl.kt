package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.dto.radarr.MovieDto
import kotlinx.coroutines.CancellationException
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.RadarrApiService
import com.example.mediamanager.data.remote.dto.radarr.AddMovieOptions
import com.example.mediamanager.data.remote.dto.radarr.AddMovieRequest
import com.example.mediamanager.data.remote.dto.radarr.CommandRequest
import com.example.mediamanager.data.remote.dto.radarr.GrabReleaseRequest
import com.example.mediamanager.domain.mapper.toDomain
import com.example.mediamanager.domain.mapper.toWantedItem
import com.example.mediamanager.domain.mapper.toPage
import com.example.mediamanager.domain.mapper.toStatusLines
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieHistoryRecord
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ArrService
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ConfigKind
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.RadarrCollection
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
class RadarrRepositoryImpl @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsDataStore: SettingsDataStore,
    snapshots: OfflineLibraryStore = OfflineLibraryStore(null, gson)
) : RadarrRepository {

    // Cache instances
    private val moviesCache = LibraryCache<Movie>(snapshots)
    private val movieCache = InMemoryCache<Movie>(Constants.Cache.LIBRARY_TTL_MS)
    private val qualityProfilesCache = InMemoryCache<List<QualityProfile>>(Constants.Cache.PROFILES_TTL_MS)
    private val rootFoldersCache = InMemoryCache<List<RootFolder>>(Constants.Cache.PROFILES_TTL_MS)
    private val tagsCache = InMemoryCache<List<MediaTag>>(Constants.Cache.PROFILES_TTL_MS)
    private val collectionResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)
    private val manualImportResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)
    private val indexerResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)
    private val downloadClientResources = InMemoryCache<JsonObject>(Constants.Cache.PROFILES_TTL_MS, maxEntries = 2000)

    // Cached API service - recreated only when base URL changes
    @Volatile
    private var cachedService: Pair<String, RadarrApiService>? = null

    // Cache keys
    private object CacheKeys {
        const val MOVIES = "radarr:movies"
        fun movie(id: Int) = "radarr:movie:$id"
        const val QUALITY_PROFILES = "radarr:qualityProfiles"
        const val ROOT_FOLDERS = "radarr:rootFolders"
        const val TAGS = "radarr:tags"
    }

    private fun buildApiService(normalizedUrl: String): RadarrApiService =
        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .callFactory(okHttpClient.forArr(normalizedUrl))
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(RadarrApiService::class.java)

    private fun createApiService(baseUrl: String): RadarrApiService {
        val normalizedUrl = baseUrl.trim().ensureTrailingSlash()
        cachedService?.let { (url, service) ->
            if (url == normalizedUrl) return service
        }
        val service = buildApiService(normalizedUrl)
        cachedService = normalizedUrl to service
        return service
    }

    private fun ApiSettings.cacheKey(resource: String) =
        serviceCacheKey(radarrUrl, radarrApiKey, resource)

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

    override suspend fun getMovies(forceRefresh: Boolean): Resource<List<Movie>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val key = settings.cacheKey(CacheKeys.MOVIES)
            fetchLibrary(
                "Radarr", key, moviesCache, forceRefresh, Array<MovieDto>::class.java,
                request = { createApiService(settings.radarrUrl).getMovies(settings.radarrApiKey) }
            ) { it.toDomain(settings.radarrUrl) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch movies: ${e.localizedMessage}")
        }
    }

    override suspend fun getCalendarMovies(start: String, end: String): Resource<List<Movie>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            val response = createApiService(settings.radarrUrl).getCalendar(start, end, settings.radarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(response.body()?.map { it.toDomain(settings.radarrUrl) }.orEmpty())
            } else {
                Resource.Error(response.toApiError("Failed to fetch Radarr calendar"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Radarr calendar: ${e.localizedMessage}")
        }
    }

    override suspend fun getMovieById(id: Int, forceRefresh: Boolean): Resource<Movie> {
        return try {
            val settings = getSettings()
            val cacheKey = settings.cacheKey(CacheKeys.movie(id))
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                movieCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getMovieById(id, settings.radarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    val movie = it.toDomain(settings.radarrUrl)
                    // Store in cache
                    movieCache.put(cacheKey, movie)
                    Resource.Success(movie)
                } ?: Resource.Error("Movie not found")
            } else {
                Resource.Error(response.toApiError("Failed to fetch movie"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch movie: ${e.localizedMessage}")
        }
    }

    override suspend fun searchMovies(term: String): Resource<List<Movie>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.lookupMovie(term, settings.radarrApiKey)
            if (response.isSuccessful) {
                val movies = response.body()?.map { it.toDomain(settings.radarrUrl) } ?: emptyList()
                Resource.Success(movies)
            } else {
                Resource.Error(response.toApiError("Search failed"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Search failed: ${e.localizedMessage}")
        }
    }

    override suspend fun addMovie(
        title: String,
        tmdbId: Int,
        qualityProfileId: Int,
        rootFolderPath: String,
        monitorMode: String,
        minimumAvailability: String,
        searchForMovie: Boolean,
        addMethod: String,
        tags: List<Int>
    ): Resource<Movie> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val isMovieMonitored = monitorMode != "none"
            val request = AddMovieRequest(
                title = title,
                tmdbId = tmdbId,
                qualityProfileId = qualityProfileId,
                rootFolderPath = rootFolderPath,
                monitored = isMovieMonitored,
                minimumAvailability = minimumAvailability,
                tags = tags,
                addOptions = AddMovieOptions(
                    monitor = monitorMode,
                    searchForMovie = searchForMovie,
                    addMethod = addMethod
                )
            )
            val response = apiService.addMovie(request, settings.radarrApiKey)
            if (response.isSuccessful) {
                response.body()?.let {
                    // Invalidate movies list cache
                    moviesCache.invalidate(settings.cacheKey(CacheKeys.MOVIES))
                    Resource.Success(it.toDomain(settings.radarrUrl))
                } ?: Resource.Error("Failed to add movie")
            } else {
                Resource.Error(response.toApiError("Failed to add movie"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to add movie: ${e.localizedMessage}")
        }
    }

    override suspend fun updateMovie(movie: Movie, moveFiles: Boolean): Resource<Movie> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            // First get the current movie to preserve all fields
            val currentResponse = apiService.getMovieById(movie.id, settings.radarrApiKey)
            val currentDto = currentResponse.body()
            if (!currentResponse.isSuccessful || currentDto == null) {
                return Resource.Error("Failed to fetch current movie")
            }
            val updatedDto = currentDto.copy(
                monitored = movie.monitored,
                qualityProfileId = movie.qualityProfileId,
                minimumAvailability = movie.minimumAvailability,
                rootFolderPath = movie.rootFolderPath,
                tags = movie.tags
            )
            val response = apiService.updateMovie(
                movie.id,
                updatedDto,
                settings.radarrApiKey,
                moveFiles = moveFiles
            )
            if (response.isSuccessful) {
                response.body()?.let {
                    // Invalidate caches
                    movieCache.invalidate(settings.cacheKey(CacheKeys.movie(movie.id)))
                    moviesCache.invalidate(settings.cacheKey(CacheKeys.MOVIES))
                    Resource.Success(it.toDomain(settings.radarrUrl))
                } ?: Resource.Error("Failed to update movie")
            } else {
                Resource.Error(response.toApiError("Failed to update movie"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to update movie: ${e.localizedMessage}")
        }
    }

    override suspend fun deleteMovie(id: Int, deleteFiles: Boolean, addImportExclusion: Boolean): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.deleteMovie(id, deleteFiles, addImportExclusion, settings.radarrApiKey)
            if (response.isSuccessful) {
                // Invalidate caches
                movieCache.invalidate(settings.cacheKey(CacheKeys.movie(id)))
                moviesCache.invalidate(settings.cacheKey(CacheKeys.MOVIES))
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to delete movie"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to delete movie: ${e.localizedMessage}")
        }
    }

    override suspend fun getQualityProfiles(forceRefresh: Boolean): Resource<List<QualityProfile>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                qualityProfilesCache.get(settings.cacheKey(CacheKeys.QUALITY_PROFILES))?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getQualityProfiles(settings.radarrApiKey)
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
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            // Check cache first unless force refresh
            if (!forceRefresh) {
                rootFoldersCache.get(settings.cacheKey(CacheKeys.ROOT_FOLDERS))?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getRootFolders(settings.radarrApiKey)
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
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            if (!forceRefresh) {
                tagsCache.get(settings.cacheKey(CacheKeys.TAGS))?.let { return Resource.Success(it) }
            }
            val response = createApiService(settings.radarrUrl).getTags(settings.radarrApiKey)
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
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            val response = createApiService(settings.radarrUrl).getQueue(settings.radarrApiKey, pageSize = 1000)
            if (response.isSuccessful) {
                Resource.Success(response.body()?.records.orEmpty().map { item ->
                    ArrQueueItem(
                        id = item.id,
                        service = "Radarr",
                        title = item.title.orEmpty(),
                        status = item.status.orEmpty(),
                        trackedStatus = item.trackedDownloadStatus.orEmpty(),
                        size = item.size ?: 0L,
                        sizeLeft = item.sizeleft ?: 0L,
                        timeLeft = item.timeleft.orEmpty(),
                        movieId = item.movieId,
                        trackedState = item.trackedDownloadState.orEmpty(),
                        statusMessages = item.statusMessages.toStatusLines(),
                        errorMessage = item.errorMessage?.takeIf { it.isNotBlank() }
                    )
                })
            } else Resource.Error(response.toApiError("Failed to fetch Radarr queue"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Radarr queue: ${e.localizedMessage}")
        }
    }

    override suspend fun removeQueueItem(id: Int, blocklist: Boolean): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            val response = createApiService(settings.radarrUrl).removeQueueItem(
                id = id,
                removeFromClient = true,
                blocklist = blocklist,
                apiKey = settings.radarrApiKey
            )
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(response.toApiError("Failed to remove Radarr queue item"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to remove Radarr queue item: ${e.localizedMessage}")
        }
    }

    override suspend fun searchMovie(movieId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val command = CommandRequest(name = "MoviesSearch", movieIds = listOf(movieId))
            val response = apiService.executeCommand(command, settings.radarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to trigger search"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to trigger search: ${e.localizedMessage}")
        }
    }

    override suspend fun refreshMovie(movieId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val command = CommandRequest(name = "RefreshMovie", movieIds = listOf(movieId))
            val response = apiService.executeCommand(command, settings.radarrApiKey)
            if (response.isSuccessful) {
                movieCache.invalidate(settings.cacheKey(CacheKeys.movie(movieId)))
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to refresh movie"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to refresh movie: ${e.localizedMessage}")
        }
    }

    override suspend fun renameMovieFiles(movieId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val command = CommandRequest(name = "RenameMovie", movieIds = listOf(movieId))
            val response = apiService.executeCommand(command, settings.radarrApiKey)
            if (response.isSuccessful) {
                movieCache.invalidate(settings.cacheKey(CacheKeys.movie(movieId)))
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to rename files"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to rename files: ${e.localizedMessage}")
        }
    }

    override suspend fun deleteMovieFile(fileId: Int): Resource<Unit> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.deleteMovieFile(fileId, settings.radarrApiKey)
            if (response.isSuccessful) {
                val scope = settings.cacheKey("")
                moviesCache.invalidate(scope + CacheKeys.MOVIES)
                movieCache.invalidateByPrefix(scope)
                Resource.Success(Unit)
            } else {
                Resource.Error(response.toApiError("Failed to delete file"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to delete file: ${e.localizedMessage}")
        }
    }

    // ===== Library file management & bulk editing =====

    private suspend fun <T> radarrCall(failure: String, block: suspend (ApiSettings, RadarrApiService) -> Resource<T>): Resource<T> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            block(settings, createApiService(settings.radarrUrl))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("$failure: ${e.localizedMessage}")
        }
    }

    private suspend fun invalidateMovies(settings: ApiSettings, ids: List<Int>) {
        val scope = settings.cacheKey("")
        moviesCache.invalidate(scope + CacheKeys.MOVIES)
        ids.forEach { movieCache.invalidate(scope + CacheKeys.movie(it)) }
    }

    override suspend fun getMovieFiles(movieId: Int): Resource<List<com.example.mediamanager.domain.model.MovieFile>> =
        radarrCall("Failed to fetch movie files") { settings, api ->
            val response = api.getMovieFiles(movieId, settings.radarrApiKey)
            if (response.isSuccessful) Resource.Success(response.body().orEmpty().map { it.toDomain() })
            else Resource.Error(response.toApiError("Failed to fetch movie files"))
        }

    override suspend fun getMovieFileIdentity(fileId: Int): Resource<com.example.mediamanager.domain.model.MediaFileIdentity> =
        radarrCall("Failed to verify movie file") { settings, api ->
            val response = api.getMovieFileById(fileId, settings.radarrApiKey)
            val identity = response.body()?.let(ArrLibraryJson::identity)
            when {
                !response.isSuccessful -> Resource.Error(response.toApiError("Failed to verify movie file"))
                identity == null -> Resource.Error("Radarr returned an unreadable movie file")
                else -> Resource.Success(identity)
            }
        }

    override suspend fun getMovieDownloadHistory(movieId: Int): Resource<List<com.example.mediamanager.domain.model.MediaDownloadHistory>> =
        radarrCall("Failed to fetch download history") { settings, api ->
            val response = api.getMovieHistoryRecords(movieId, settings.radarrApiKey)
            if (response.isSuccessful) Resource.Success(response.body().orEmpty().mapNotNull(ArrLibraryJson::history))
            else Resource.Error(response.toApiError("Failed to fetch download history"))
        }

    override suspend fun markHistoryFailed(historyId: Int): Resource<Unit> =
        radarrCall("Failed to mark release failed") { settings, api ->
            val response = api.markHistoryFailed(historyId, settings.radarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(response.toApiError("Failed to mark release failed"))
        }

    override suspend fun editMovies(ids: List<Int>, monitored: Boolean?, qualityProfileId: Int?): Resource<Unit> {
        if (ids.isEmpty()) return Resource.Success(Unit)
        return radarrCall("Failed to update movies") { settings, api ->
            val body = ArrLibraryJson.editorBody(
                "movieIds", ids,
                mapOf("moveFiles" to false, "monitored" to monitored, "qualityProfileId" to qualityProfileId)
            )
            val response = api.editMovies(body, settings.radarrApiKey)
            if (response.isSuccessful) {
                invalidateMovies(settings, ids)
                Resource.Success(Unit)
            } else Resource.Error(response.toApiError("Failed to update movies"))
        }
    }

    override suspend fun deleteMovies(ids: List<Int>, deleteFiles: Boolean, addImportExclusion: Boolean): Resource<Unit> {
        if (ids.isEmpty()) return Resource.Success(Unit)
        return radarrCall("Failed to delete movies") { settings, api ->
            val body = ArrLibraryJson.editorBody(
                "movieIds", ids,
                mapOf("deleteFiles" to deleteFiles, "addImportExclusion" to addImportExclusion)
            )
            val response = api.deleteMoviesBulk(body, settings.radarrApiKey)
            if (response.isSuccessful) {
                invalidateMovies(settings, ids)
                Resource.Success(Unit)
            } else Resource.Error(response.toApiError("Failed to delete movies"))
        }
    }

    override suspend fun searchMoviesById(ids: List<Int>): Resource<Unit> {
        if (ids.isEmpty()) return Resource.Success(Unit)
        return radarrCall("Failed to trigger search") { settings, api ->
            val response = api.executeCommand(
                CommandRequest(name = "MoviesSearch", movieIds = ids.distinct().sorted()),
                settings.radarrApiKey
            )
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(response.toApiError("Failed to trigger search"))
        }
    }

    override suspend fun updateCollectionOptions(
        id: Int,
        monitored: Boolean?,
        monitorMovies: Boolean?,
        searchOnAdd: Boolean?
    ): Resource<Unit> = radarrCall("Failed to update collection") { settings, api ->
        val body = ArrLibraryJson.editorBody(
            "collectionIds", listOf(id),
            mapOf("monitored" to monitored, "monitorMovies" to monitorMovies, "searchOnAdd" to searchOnAdd)
        )
        val response = api.updateCollections(body, settings.radarrApiKey)
        if (response.isSuccessful) {
            if (monitorMovies == true) moviesCache.invalidate(settings.cacheKey(CacheKeys.MOVIES))
            Resource.Success(Unit)
        } else Resource.Error(response.toApiError("Failed to update collection"))
    }

    override suspend fun getReleasesForMovie(movieId: Int): Resource<List<MovieRelease>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getReleasesForMovie(movieId, settings.radarrApiKey)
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
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val request = GrabReleaseRequest(guid = guid, indexerId = indexerId)
            val response = apiService.grabRelease(request, settings.radarrApiKey)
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

    override suspend fun getMovieHistory(movieId: Int): Resource<List<MovieHistoryRecord>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getMovieHistory(movieId, settings.radarrApiKey)
            if (response.isSuccessful) {
                val history = response.body()?.map { it.toDomain() } ?: emptyList()
                Resource.Success(history)
            } else {
                Resource.Error(response.toApiError("Failed to fetch history"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch history: ${e.localizedMessage}")
        }
    }

    // Wanted/Missing
    override suspend fun getWantedMissing(): Resource<List<WantedItem.Movie>> {
        val settings = getSettings()
        return arrRequest("Radarr", settings.isRadarrConfigured, "Failed to fetch wanted movies") {
            val apiService = createApiService(settings.radarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                val body = apiService.getWantedMissing(settings.radarrApiKey, page = page, pageSize = size)
                    .bodyOrThrow("Failed to fetch wanted movies")
                com.example.mediamanager.data.remote.ArrPage(body.page, body.pageSize, body.totalRecords,
                    body.records.orEmpty().map { it.toWantedItem(settings.radarrUrl) })
            }
        }
    }

    override suspend fun getWantedCutoff(): Resource<List<WantedItem.Movie>> {
        val settings = getSettings()
        return arrRequest("Radarr", settings.isRadarrConfigured, "Failed to fetch cutoff-unmet movies") {
            val apiService = createApiService(settings.radarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                val body = apiService.getWantedCutoff(settings.radarrApiKey, page, size)
                    .bodyOrThrow("Failed to fetch cutoff-unmet movies")
                com.example.mediamanager.data.remote.ArrPage(body.page, body.pageSize, body.totalRecords,
                    body.records.orEmpty().map {
                        it.toWantedItem(settings.radarrUrl).copy(kind = com.example.mediamanager.domain.model.WantedKind.CUTOFF_UNMET)
                    })
            }
        }
    }

    // Troubleshooting
    override suspend fun getLogs(limit: Int): Resource<List<LogRecord>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getLogs(settings.radarrApiKey, pageSize = limit)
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
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.getBackups(settings.radarrApiKey)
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
            if (!settings.isRadarrConfigured) {
                return Resource.Error("Radarr is not configured")
            }
            val apiService = createApiService(settings.radarrUrl)
            val response = apiService.restoreBackup(id, settings.radarrApiKey)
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

    override suspend fun getCollections(): Resource<List<RadarrCollection>> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
        val response = createApiService(settings.radarrUrl).getCollections(settings.radarrApiKey)
        if (!response.isSuccessful) return Resource.Error(response.toApiError("Failed to fetch collections"))
        val scope = settings.cacheKey("")
        val collections = response.body().orEmpty().mapNotNull { json ->
            val id = json.int("id") ?: return@mapNotNull null
            collectionResources.put(scope + id.toString(), json.deepCopy())
            RadarrCollection(
                id = id,
                title = json.string("title"),
                overview = json.string("overview"),
                monitored = json.bool("monitored", true),
                qualityProfileId = json.int("qualityProfileId") ?: 0,
                rootFolderPath = json.string("rootFolderPath"),
                movieCount = json.arrayOrNull("movies")?.size()
                    ?: json.objectOrNull("statistics")?.int("movieCount")
                    ?: 0,
                missingMovies = json.int("missingMovies") ?: 0,
                searchOnAdd = json.bool("searchOnAdd")
            )
        }
        Resource.Success(collections)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to fetch collections: ${e.localizedMessage}")
        }
    }

    override suspend fun updateCollection(collection: RadarrCollection): Resource<RadarrCollection> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
        val cacheKey = settings.cacheKey(collection.id.toString())
        val resource = collectionResources.get(cacheKey)?.deepCopy()
            ?: return Resource.Error("Refresh collections before editing")
        resource.addProperty("monitored", collection.monitored)
        if (collection.qualityProfileId > 0) resource.addProperty("qualityProfileId", collection.qualityProfileId)
        if (collection.rootFolderPath.isNotBlank()) resource.addProperty("rootFolderPath", collection.rootFolderPath)
        val response = createApiService(settings.radarrUrl)
            .updateCollection(collection.id, resource, settings.radarrApiKey)
        if (response.isSuccessful) {
            response.body()?.let { collectionResources.put(cacheKey, it.deepCopy()) }
            Resource.Success(collection)
        } else Resource.Error(response.toApiError("Failed to update collection"))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to update collection: ${e.localizedMessage}")
        }
    }

    override suspend fun getManualImports(folder: String): Resource<List<ManualImportItem>> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
        if (folder.isBlank()) return Resource.Error("Enter a folder to scan")
        val response = createApiService(settings.radarrUrl)
            .getManualImports(folder, apiKey = settings.radarrApiKey)
        if (!response.isSuccessful) return Resource.Error(response.toApiError("Failed to scan folder"))
        val scope = settings.cacheKey("")
        manualImportResources.invalidateByPrefix(scope)
        Resource.Success(response.body().orEmpty().map { json ->
            val path = json.string("path")
            manualImportResources.put(scope + path, json.deepCopy())
            json.toManualImport(ArrService.RADARR)
        })
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Failed to scan folder: ${e.localizedMessage}")
        }
    }

    override suspend fun importManually(paths: List<String>): Resource<Unit> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
        val scope = settings.cacheKey("")
        val resources = paths.map { manualImportResources.get(scope + it)
            ?: return Resource.Error("Scan the folder again before importing") }.map { item ->
            item.deepCopy().apply { addProperty("replaceExistingFiles", true) }
        }
        if (resources.isEmpty()) return Resource.Error("Select at least one matched file")
        val response = createApiService(settings.radarrUrl).importManually(resources, settings.radarrApiKey)
        if (response.isSuccessful) Resource.Success(Unit)
        else Resource.Error(response.toApiError("Manual import failed"))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Manual import failed: ${e.localizedMessage}")
        }
    }

    override suspend fun getIndexers(): Resource<List<ArrServiceConfig>> =
        getConfigs(ConfigKind.INDEXER)

    override suspend fun getDownloadClients(): Resource<List<ArrServiceConfig>> =
        getConfigs(ConfigKind.DOWNLOAD_CLIENT)

    private suspend fun getConfigs(kind: ConfigKind): Resource<List<ArrServiceConfig>> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
        val response = if (kind == ConfigKind.INDEXER) {
            createApiService(settings.radarrUrl).getIndexers(settings.radarrApiKey)
        } else {
            createApiService(settings.radarrUrl).getDownloadClients(settings.radarrApiKey)
        }
        if (!response.isSuccessful) return Resource.Error(response.toApiError("Failed to fetch configuration"))
        val target = if (kind == ConfigKind.INDEXER) indexerResources else downloadClientResources
        val scope = settings.cacheKey("")
        target.invalidateByPrefix(scope)
        Resource.Success(response.body().orEmpty().mapNotNull { json ->
            val id = json.int("id") ?: return@mapNotNull null
            target.put(scope + id.toString(), json.deepCopy())
            json.toConfig(ArrService.RADARR, kind, id)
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

    private suspend fun updateConfig(
        kind: ConfigKind,
        id: Int,
        enabled: Boolean,
        priority: Int
    ): Resource<Unit> {
        return try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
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
            createApiService(settings.radarrUrl).updateIndexer(id, json, settings.radarrApiKey)
        } else {
            createApiService(settings.radarrUrl).updateDownloadClient(id, json, settings.radarrApiKey)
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
        if (!settings.isRadarrConfigured) Resource.Error("Radarr is not configured")
        else {
            val response = createApiService(settings.radarrUrl).testAllIndexers(settings.radarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit) else Resource.Error(response.toApiError("Indexer test failed"))
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Indexer test failed: ${e.localizedMessage}")
    }

    override suspend fun testAllDownloadClients(): Resource<Unit> = try {
        val settings = getSettings()
        if (!settings.isRadarrConfigured) Resource.Error("Radarr is not configured")
        else {
            val response = createApiService(settings.radarrUrl).testAllDownloadClients(settings.radarrApiKey)
            if (response.isSuccessful) Resource.Success(Unit) else Resource.Error(response.toApiError("Download client test failed"))
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Download client test failed: ${e.localizedMessage}")
    }

    override suspend fun getHealthWarnings(): Resource<List<ArrHealthWarning>> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            val response = createApiService(settings.radarrUrl).getHealth(settings.radarrApiKey)
            if (response.isSuccessful) {
                Resource.Success(response.body().orEmpty().map { item ->
                    ArrHealthWarning(
                        source = item.string("source").ifBlank { "Radarr" },
                        type = item.string("type").ifBlank { "warning" },
                        message = item.string("message").ifBlank { "Radarr reported a health warning." }
                    )
                })
            } else Resource.Error(response.toApiError("Failed to fetch Radarr health"))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Radarr health: ${e.localizedMessage}")
        }
    }

    override suspend fun getUpdateStatus(): Resource<ArrUpdateStatus> {
        return try {
            val settings = getSettings()
            if (!settings.isRadarrConfigured) return Resource.Error("Radarr is not configured")
            val api = createApiService(settings.radarrUrl)
            val (statusResponse, updatesResponse) = coroutineScope {
                val statusDeferred = async { api.getSystemStatus(settings.radarrApiKey) }
                val updatesDeferred = async { api.getUpdates(settings.radarrApiKey) }
                statusDeferred.await() to updatesDeferred.await()
            }
            if (!statusResponse.isSuccessful) {
                Resource.Error(statusResponse.toApiError("Failed to fetch Radarr version"))
            } else if (!updatesResponse.isSuccessful) {
                Resource.Error(updatesResponse.toApiError("Failed to fetch Radarr updates"))
            } else {
                val current = statusResponse.body()?.version.orEmpty()
                val available = updatesResponse.body().orEmpty().firstOrNull { update ->
                    update.bool("installable") || (update.bool("latest") && !update.bool("installed"))
                }?.string("version")
                Resource.Success(ArrUpdateStatus("Radarr", current, available))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch Radarr updates: ${e.localizedMessage}")
        }
    }

    private fun JsonObject.toManualImport(service: ArrService): ManualImportItem {
        val movie = objectOrNull("movie")
        val qualityName = objectOrNull("quality")?.objectOrNull("quality")?.string("name").orEmpty()
        return ManualImportItem(
            service = service,
            path = string("path"),
            name = string("name").ifBlank { string("relativePath").ifBlank { string("path").substringAfterLast('/') } },
            size = long("size") ?: 0L,
            mediaId = int("movieId") ?: movie?.int("id"),
            mediaTitle = movie?.string("title").orEmpty(),
            seasonNumber = null,
            episodeNumbers = emptyList(),
            quality = qualityName,
            rejections = stringList("rejections")
        )
    }

    private fun JsonObject.toConfig(service: ArrService, kind: ConfigKind, id: Int) = ArrServiceConfig(
        service = service,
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
        return arrRequest("Radarr", settings.isRadarrConfigured, "Failed to fetch Radarr history") {
            createApiService(settings.radarrUrl)
                .getActivityHistory(settings.radarrApiKey, pageSize = pageSize)
                .bodyOrThrow("Failed to fetch Radarr history")
                .toPage("Radarr").records
        }
    }

    override suspend fun getBlocklist(): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>> {
        val settings = getSettings()
        return arrRequest("Radarr", settings.isRadarrConfigured, "Failed to fetch Radarr blocklist") {
            val api = createApiService(settings.radarrUrl)
            com.example.mediamanager.data.remote.ArrPagination.fetchAll(idOf = { it.id }) { page, size ->
                api.getBlocklist(settings.radarrApiKey, page = page, pageSize = size)
                    .bodyOrThrow("Failed to fetch Radarr blocklist").toPage("Radarr")
            }
        }
    }

    override suspend fun deleteBlocklistItem(id: Int): Resource<Unit> {
        val settings = getSettings()
        return arrRequest("Radarr", settings.isRadarrConfigured, "Failed to remove blocklist item") {
            createApiService(settings.radarrUrl).deleteBlocklistItem(id, settings.radarrApiKey)
                .ensureSuccess("Failed to remove blocklist item")
        }
    }
}
