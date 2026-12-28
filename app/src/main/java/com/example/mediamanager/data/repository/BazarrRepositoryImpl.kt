package com.example.mediamanager.data.repository

import kotlinx.coroutines.CancellationException
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.BazarrApiService
import com.example.mediamanager.domain.mapper.toDomain
import com.example.mediamanager.domain.model.BazarrEpisodeSubtitleState
import com.example.mediamanager.domain.model.BazarrMovieSubtitleState
import com.example.mediamanager.domain.model.BazarrWantedCounts
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.BazarrWantedResult
import com.example.mediamanager.util.Constants
import com.example.mediamanager.util.serviceCacheKey
import com.example.mediamanager.util.InMemoryCache
import com.example.mediamanager.util.Resource
import com.example.mediamanager.util.ensureTrailingSlash
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BazarrRepositoryImpl @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsDataStore: SettingsDataStore
) : BazarrRepository {

    private val movieStateCache = InMemoryCache<BazarrMovieSubtitleState>(Constants.Cache.LIBRARY_TTL_MS)
    private val seriesEpisodesCache = InMemoryCache<List<BazarrEpisodeSubtitleState>>(Constants.Cache.LIBRARY_TTL_MS)

    @Volatile
    private var cachedService: Pair<String, BazarrApiService>? = null

    private val _subtitleDataChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val subtitleDataChanged: SharedFlow<Unit> = _subtitleDataChanged.asSharedFlow()

    private object CacheKeys {
        fun movieState(radarrId: Int) = "bazarr:movie:$radarrId"
        fun seriesEpisodes(seriesId: Int) = "bazarr:series:$seriesId"
    }

    private fun buildApiService(normalizedUrl: String): BazarrApiService =
        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(BazarrApiService::class.java)

    private fun createApiService(baseUrl: String): BazarrApiService {
        val normalizedUrl = baseUrl.trim().ensureTrailingSlash()
        cachedService?.let { (url, service) ->
            if (url == normalizedUrl) return service
        }
        val service = buildApiService(normalizedUrl)
        cachedService = normalizedUrl to service
        return service
    }

    private suspend fun getSettings() = settingsDataStore.apiSettings.first()

    /**
     * Executes a Bazarr API call with automatic settings validation, request-scoped cache keys,
     * and error handling. Eliminates the repeated boilerplate across all repository methods.
     */
    private suspend fun <T> withBazarrApi(
        block: suspend (api: BazarrApiService, apiKey: String, cacheScope: String) -> Resource<T>
    ): Resource<T> {
        return try {
            val settings = getSettings()
            if (!settings.isBazarrConfigured) {
                return Resource.Error("Bazarr is not configured")
            }
            val apiService = createApiService(settings.bazarrUrl)
            block(apiService, settings.bazarrApiKey, serviceCacheKey(settings.bazarrUrl, settings.bazarrApiKey, ""))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.localizedMessage ?: "Unknown Bazarr error")
        }
    }

    /**
     * Convenience for API calls that just need a successful Response mapped to a result.
     */
    private suspend fun <T, R> withBazarrResponse(
        errorPrefix: String,
        call: suspend (api: BazarrApiService, apiKey: String) -> Response<T>,
        transform: (T) -> R
    ): Resource<R> = withBazarrApi { api, apiKey, _ ->
        val response = call(api, apiKey)
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                Resource.Success(transform(body))
            } else {
                Resource.Error("$errorPrefix: empty response")
            }
        } else {
            Resource.Error("$errorPrefix: ${response.code()}")
        }
    }

    override suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean> {
        return try {
            if (baseUrl.isBlank() || apiKey.isBlank()) {
                return Resource.Error("URL and API key are required")
            }
            val apiService = buildApiService(baseUrl.trim().ensureTrailingSlash())
            val response = apiService.getSystemStatus(apiKey)
            if (response.isSuccessful && response.body()?.data != null) {
                Resource.Success(true)
            } else {
                Resource.Error("Connection failed: ${response.code()}")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Connection failed: ${e.localizedMessage}")
        }
    }

    override suspend fun getSystemStatus(): Resource<String> = withBazarrResponse(
        errorPrefix = "Failed to fetch Bazarr status",
        call = { api, apiKey -> api.getSystemStatus(apiKey) },
        transform = { it.data?.bazarrVersion ?: "Unknown" }
    )

    override suspend fun getWantedMovies(start: Int, length: Int): Resource<BazarrWantedResult<BazarrWantedItem.Movie>> =
        withBazarrResponse(
            errorPrefix = "Failed to fetch wanted movies",
            call = { api, apiKey -> api.getWantedMovies(apiKey, start, length) },
            transform = { dto ->
                BazarrWantedResult(
                    items = dto.data?.mapNotNull { it.toDomain() } ?: emptyList(),
                    total = dto.total ?: 0
                )
            }
        )

    override suspend fun getWantedEpisodes(start: Int, length: Int): Resource<BazarrWantedResult<BazarrWantedItem.Episode>> =
        withBazarrResponse(
            errorPrefix = "Failed to fetch wanted episodes",
            call = { api, apiKey -> api.getWantedEpisodes(apiKey, start, length) },
            transform = { dto ->
                BazarrWantedResult(
                    items = dto.data?.mapNotNull { it.toDomain() } ?: emptyList(),
                    total = dto.total ?: 0
                )
            }
        )

    override suspend fun getMovieSubtitleState(radarrId: Int, forceRefresh: Boolean): Resource<BazarrMovieSubtitleState> {
        val cacheKey = CacheKeys.movieState(radarrId)
        return withBazarrApi { api, apiKey, cacheScope ->
            if (!forceRefresh) {
                movieStateCache.get(cacheScope + cacheKey)?.let { return@withBazarrApi Resource.Success(it) }
            }
            val response = api.getMovieSubtitleState(apiKey, listOf(radarrId))
            if (response.isSuccessful) {
                val state = response.body()?.data?.firstOrNull()?.toDomain()
                if (state != null) {
                    movieStateCache.put(cacheScope + cacheKey, state)
                    Resource.Success(state)
                } else {
                    Resource.Error("Movie subtitle state not found")
                }
            } else {
                Resource.Error("Failed to fetch movie subtitle state: ${response.code()}")
            }
        }
    }

    override suspend fun getEpisodeSubtitleStates(seriesId: Int, forceRefresh: Boolean): Resource<List<BazarrEpisodeSubtitleState>> {
        val cacheKey = CacheKeys.seriesEpisodes(seriesId)
        return withBazarrApi { api, apiKey, cacheScope ->
            if (!forceRefresh) {
                seriesEpisodesCache.get(cacheScope + cacheKey)?.let { return@withBazarrApi Resource.Success(it) }
            }
            val response = api.getSeriesEpisodeSubtitleStates(apiKey, listOf(seriesId))
            if (response.isSuccessful) {
                val episodes = response.body()?.data?.mapNotNull { it.toDomain() } ?: emptyList()
                seriesEpisodesCache.put(cacheScope + cacheKey, episodes)
                Resource.Success(episodes)
            } else {
                Resource.Error("Failed to fetch episode subtitle states: ${response.code()}")
            }
        }
    }

    override suspend fun searchMissingMovieSubtitles(radarrId: Int): Resource<Unit> = withBazarrApi { api, apiKey, cacheScope ->
        val response = api.searchMissingMovieSubtitles(apiKey, radarrId)
        if (response.isSuccessful) {
            movieStateCache.invalidate(cacheScope + CacheKeys.movieState(radarrId))
            Resource.Success(Unit)
        } else {
            Resource.Error("Failed to search missing subtitles: ${response.code()}")
        }
    }

    override suspend fun searchMissingSeriesSubtitles(seriesId: Int): Resource<Unit> = withBazarrApi { api, apiKey, cacheScope ->
        val response = api.searchMissingSeriesSubtitles(apiKey, seriesId)
        if (response.isSuccessful) {
            seriesEpisodesCache.invalidate(cacheScope + CacheKeys.seriesEpisodes(seriesId))
            Resource.Success(Unit)
        } else {
            Resource.Error("Failed to search missing subtitles: ${response.code()}")
        }
    }

    override suspend fun downloadMovieSubtitle(
        radarrId: Int,
        languageCode2: String,
        forced: Boolean,
        hi: Boolean
    ): Resource<Unit> = withBazarrApi { api, apiKey, cacheScope ->
        val response = api.downloadMovieSubtitle(apiKey, radarrId, languageCode2, forced.toString(), hi.toString())
        if (response.isSuccessful) {
            movieStateCache.invalidate(cacheScope + CacheKeys.movieState(radarrId))
            _subtitleDataChanged.tryEmit(Unit)
            Resource.Success(Unit)
        } else {
            Resource.Error("Failed to download subtitle: ${response.code()}")
        }
    }

    override suspend fun downloadEpisodeSubtitle(
        seriesId: Int,
        episodeId: Int,
        languageCode2: String,
        forced: Boolean,
        hi: Boolean
    ): Resource<Unit> = withBazarrApi { api, apiKey, cacheScope ->
        val response = api.downloadEpisodeSubtitle(apiKey, seriesId, episodeId, languageCode2, forced.toString(), hi.toString())
        if (response.isSuccessful) {
            seriesEpisodesCache.invalidate(cacheScope + CacheKeys.seriesEpisodes(seriesId))
            _subtitleDataChanged.tryEmit(Unit)
            Resource.Success(Unit)
        } else {
            Resource.Error("Failed to download subtitle: ${response.code()}")
        }
    }

    override suspend fun getWantedCounts(): Resource<BazarrWantedCounts> = withBazarrResponse(
        errorPrefix = "Failed to fetch subtitle gap counts",
        call = { api, apiKey -> api.getWantedCounts(apiKey) },
        transform = { BazarrWantedCounts(episodes = it.episodes ?: 0, movies = it.movies ?: 0) }
    )
}
