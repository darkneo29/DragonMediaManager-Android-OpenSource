package com.example.mediamanager.data.repository

import kotlinx.coroutines.CancellationException
import android.util.Log
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.TmdbApiService
import com.example.mediamanager.domain.mapper.TmdbMapper.toDomain
import com.example.mediamanager.domain.mapper.TmdbMapper.toMovieDomainList
import com.example.mediamanager.domain.mapper.TmdbMapper.toTVShowDomainList
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbMovieDetails
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.domain.model.TmdbTVShowDetails
import com.example.mediamanager.util.Constants
import com.example.mediamanager.util.InMemoryCache
import com.example.mediamanager.util.Resource
import com.example.mediamanager.util.serviceCacheKey
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

/** TMDB movie lists shown on Discover. */
enum class TmdbMovieList(val cacheKey: String) {
    TRENDING("tmdb:trending:movies"),
    POPULAR("tmdb:popular:movies"),
    TOP_RATED("tmdb:toprated:movies"),
    NOW_PLAYING("tmdb:nowplaying:movies"),
    UPCOMING("tmdb:upcoming:movies")
}

/** TMDB TV lists shown on Discover. */
enum class TmdbTVList(val cacheKey: String) {
    TRENDING("tmdb:trending:tv"),
    POPULAR("tmdb:popular:tv"),
    TOP_RATED("tmdb:toprated:tv"),
    ON_THE_AIR("tmdb:onair:tv"),
    AIRING_TODAY("tmdb:airingtoday:tv")
}

interface TmdbRepository {
    suspend fun getTrendingMovies(forceRefresh: Boolean = false): Resource<List<TmdbMovie>>
    suspend fun getTrendingTVShows(forceRefresh: Boolean = false): Resource<List<TmdbTVShow>>
    suspend fun getUpcomingMovies(forceRefresh: Boolean = false): Resource<List<TmdbMovie>>
    suspend fun getOnTheAirTVShows(forceRefresh: Boolean = false): Resource<List<TmdbTVShow>>
    suspend fun searchMovies(query: String): Resource<List<TmdbMovie>>
    suspend fun searchTVShows(query: String): Resource<List<TmdbTVShow>>
    suspend fun getMovieDetails(movieId: Int): Resource<TmdbMovieDetails>
    suspend fun getTVShowDetails(tvShowId: Int): Resource<TmdbTVShowDetails>
    suspend fun getTVShowExternalIds(tvShowId: Int): Resource<Int?> // Returns TVDB ID
    suspend fun getMovieTrailerUrl(tmdbId: Int): Resource<String?> // Returns YouTube URL
    suspend fun getTVShowTrailerUrl(tmdbId: Int): Resource<String?> // Returns YouTube URL (requires TMDB ID)
    suspend fun getTVShowTrailerUrlByTvdbId(tvdbId: Int): Resource<String?> // Returns YouTube URL (looks up via TVDB ID)
    suspend fun testConnection(token: String): Resource<Unit>

    /** Any Discover movie list (cached with the TMDB TTL). */
    suspend fun getMovieList(list: TmdbMovieList, forceRefresh: Boolean = false): Resource<List<TmdbMovie>>

    /** Any Discover TV list (cached with the TMDB TTL). */
    suspend fun getTVShowList(list: TmdbTVList, forceRefresh: Boolean = false): Resource<List<TmdbTVShow>>
}

@Singleton
class TmdbRepositoryImpl @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) : TmdbRepository {

    // Cache instances
    private val movieListCache = InMemoryCache<List<TmdbMovie>>(Constants.Cache.TMDB_TTL_MS)
    private val tvShowListCache = InMemoryCache<List<TmdbTVShow>>(Constants.Cache.TMDB_TTL_MS)

    // Cached API service + token held atomically to prevent torn reads
    @Volatile
    private var cachedService: Pair<String, TmdbApiService>? = null
    private val apiServiceMutex = Mutex()

    // Cache keys
    private object CacheKeys {
        const val TRENDING_MOVIES = "tmdb:trending:movies"
        const val TRENDING_TV = "tmdb:trending:tv"
        const val UPCOMING_MOVIES = "tmdb:upcoming:movies"
        const val ON_AIR_TV = "tmdb:onair:tv"
    }

    private suspend fun configuredToken(): String? {
        val settings = settingsDataStore.apiSettings.first()
        return if (settings.isTmdbConfigured) settings.tmdbToken.trim() else null
    }

    private fun scopedCacheKey(token: String, key: String): String =
        serviceCacheKey(TmdbApiService.BASE_URL, token, key)

    private suspend fun getApiService(): TmdbApiService? {
        val currentToken = configuredToken() ?: return null
        return getApiService(currentToken)
    }

    private suspend fun getApiService(currentToken: String): TmdbApiService {
        // Return cached instance if token hasn't changed
        cachedService?.let { (token, service) ->
            if (token == currentToken) return service
        }

        // Use mutex to prevent TOCTOU race condition on concurrent creation
        return apiServiceMutex.withLock {
            // Double-check after acquiring lock
            cachedService?.let { (token, service) ->
                if (token == currentToken) return@withLock service
            }

            // Create new instance and cache it atomically
            val client = okHttpClient.newBuilder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .addHeader("Authorization", "Bearer $currentToken")
                        .addHeader("accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .build()

            val apiService = Retrofit.Builder()
                .baseUrl(TmdbApiService.BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(TmdbApiService::class.java)

            cachedService = currentToken to apiService
            apiService
        }
    }

    override suspend fun getTrendingMovies(forceRefresh: Boolean): Resource<List<TmdbMovie>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, CacheKeys.TRENDING_MOVIES)
            if (!forceRefresh) {
                movieListCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val api = getApiService(token)
            val response = api.getTrendingMovies()
            val movies = response.results.toMovieDomainList()
            movieListCache.put(cacheKey, movies)
            Resource.Success(movies)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch trending movies")
        }
    }

    override suspend fun getTrendingTVShows(forceRefresh: Boolean): Resource<List<TmdbTVShow>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, CacheKeys.TRENDING_TV)
            if (!forceRefresh) {
                tvShowListCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val api = getApiService(token)
            val response = api.getTrendingTVShows()
            val shows = response.results.toTVShowDomainList()
            tvShowListCache.put(cacheKey, shows)
            Resource.Success(shows)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch trending TV shows")
        }
    }

    override suspend fun getUpcomingMovies(forceRefresh: Boolean): Resource<List<TmdbMovie>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, CacheKeys.UPCOMING_MOVIES)
            if (!forceRefresh) {
                movieListCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val api = getApiService(token)
            val response = api.getUpcomingMovies()
            val movies = response.results.toMovieDomainList()
            movieListCache.put(cacheKey, movies)
            Resource.Success(movies)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch upcoming movies")
        }
    }

    override suspend fun getOnTheAirTVShows(forceRefresh: Boolean): Resource<List<TmdbTVShow>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, CacheKeys.ON_AIR_TV)
            if (!forceRefresh) {
                tvShowListCache.get(cacheKey)?.let { cached ->
                    return Resource.Success(cached)
                }
            }
            val api = getApiService(token)
            val response = api.getOnTheAirTVShows()
            val shows = response.results.toTVShowDomainList()
            tvShowListCache.put(cacheKey, shows)
            Resource.Success(shows)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch on-the-air TV shows")
        }
    }

    override suspend fun searchMovies(query: String): Resource<List<TmdbMovie>> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.searchMovies(query)
            Resource.Success(response.results.toMovieDomainList())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to search movies")
        }
    }

    override suspend fun searchTVShows(query: String): Resource<List<TmdbTVShow>> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.searchTVShows(query)
            Resource.Success(response.results.toTVShowDomainList())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to search TV shows")
        }
    }

    override suspend fun getMovieDetails(movieId: Int): Resource<TmdbMovieDetails> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.getMovieDetails(movieId)
            Resource.Success(response.toDomain())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch movie details")
        }
    }

    override suspend fun getTVShowDetails(tvShowId: Int): Resource<TmdbTVShowDetails> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.getTVShowDetails(tvShowId)
            Resource.Success(response.toDomain())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch TV show details")
        }
    }

    override suspend fun getTVShowExternalIds(tvShowId: Int): Resource<Int?> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.getTVShowExternalIds(tvShowId)
            Resource.Success(response.tvdbId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch TV show external IDs")
        }
    }

    override suspend fun getMovieTrailerUrl(tmdbId: Int): Resource<String?> {
        return try {
            logDebug("Fetching trailer for movie tmdbId: $tmdbId")
            val api = getApiService()
            if (api == null) {
                logDebug("TMDB API service is null - not configured")
                return Resource.Error("TMDB not configured")
            }
            val response = api.getMovieVideos(tmdbId)
            logDebug("Got ${response.results.size} videos for movie $tmdbId")
            response.results.forEach { video ->
                logDebug("  Video: ${video.name}, type: ${video.type}, site: ${video.site}, key: ${video.key}")
            }
            val trailer = findBestTrailer(response.results)
            val url = trailer?.let { "https://www.youtube.com/watch?v=${it.key}" }
            logDebug("Best trailer URL: $url")
            Resource.Success(url)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logDebug("Error fetching trailer: ${e.message}", e)
            Resource.Error(e.message ?: "Failed to fetch movie trailer")
        }
    }

    companion object {
        private const val TAG = "TmdbRepository"
    }

    private fun logDebug(message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable == null) {
                Log.d(TAG, message)
            } else {
                Log.d(TAG, message, throwable)
            }
        }
    }

    override suspend fun getTVShowTrailerUrl(tmdbId: Int): Resource<String?> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")
            val response = api.getTVShowVideos(tmdbId)
            val trailer = findBestTrailer(response.results)
            Resource.Success(trailer?.let { "https://www.youtube.com/watch?v=${it.key}" })
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch TV show trailer")
        }
    }

    override suspend fun getTVShowTrailerUrlByTvdbId(tvdbId: Int): Resource<String?> {
        return try {
            val api = getApiService() ?: return Resource.Error("TMDB not configured")

            // First, look up the TMDB ID using the TVDB ID
            val findResponse = api.findByExternalId(tvdbId.toString(), "tvdb_id")
            val tmdbId = findResponse.tvResults.firstOrNull()?.id
                ?: return Resource.Success(null) // No matching show found

            // Now get the videos using the TMDB ID
            val videosResponse = api.getTVShowVideos(tmdbId)
            val trailer = findBestTrailer(videosResponse.results)
            Resource.Success(trailer?.let { "https://www.youtube.com/watch?v=${it.key}" })
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch TV show trailer")
        }
    }

    /**
     * Find the best trailer from a list of videos.
     * Prioritizes: Official Trailers > Trailers > Teasers, all on YouTube only.
     */
    private fun findBestTrailer(videos: List<com.example.mediamanager.data.remote.dto.TmdbVideoDto>): com.example.mediamanager.data.remote.dto.TmdbVideoDto? {
        val youtubeVideos = videos.filter { it.site.equals("YouTube", ignoreCase = true) }

        // Priority: Official Trailer > Trailer > Teaser
        return youtubeVideos.firstOrNull { it.type == "Trailer" && it.official == true }
            ?: youtubeVideos.firstOrNull { it.type == "Trailer" }
            ?: youtubeVideos.firstOrNull { it.type == "Teaser" }
            ?: youtubeVideos.firstOrNull()
    }

    override suspend fun getMovieList(list: TmdbMovieList, forceRefresh: Boolean): Resource<List<TmdbMovie>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, list.cacheKey)
            if (!forceRefresh) {
                movieListCache.get(cacheKey)?.let { return Resource.Success(it) }
            }
            val api = getApiService(token)
            val response = when (list) {
                TmdbMovieList.TRENDING -> api.getTrendingMovies()
                TmdbMovieList.POPULAR -> api.getPopularMovies()
                TmdbMovieList.TOP_RATED -> api.getTopRatedMovies()
                TmdbMovieList.NOW_PLAYING -> api.getNowPlayingMovies()
                TmdbMovieList.UPCOMING -> api.getUpcomingMovies()
            }
            val movies = response.results.toMovieDomainList()
            movieListCache.put(cacheKey, movies)
            Resource.Success(movies)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch movies")
        }
    }

    override suspend fun getTVShowList(list: TmdbTVList, forceRefresh: Boolean): Resource<List<TmdbTVShow>> {
        return try {
            val token = configuredToken() ?: return Resource.Error("TMDB not configured")
            val cacheKey = scopedCacheKey(token, list.cacheKey)
            if (!forceRefresh) {
                tvShowListCache.get(cacheKey)?.let { return Resource.Success(it) }
            }
            val api = getApiService(token)
            val response = when (list) {
                TmdbTVList.TRENDING -> api.getTrendingTVShows()
                TmdbTVList.POPULAR -> api.getPopularTVShows()
                TmdbTVList.TOP_RATED -> api.getTopRatedTVShows()
                TmdbTVList.ON_THE_AIR -> api.getOnTheAirTVShows()
                TmdbTVList.AIRING_TODAY -> api.getAiringTodayTVShows()
            }
            val shows = response.results.toTVShowDomainList()
            tvShowListCache.put(cacheKey, shows)
            Resource.Success(shows)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Failed to fetch TV shows")
        }
    }

    override suspend fun testConnection(token: String): Resource<Unit> {
        return try {
            if (token.isBlank()) {
                return Resource.Error("Token is required")
            }

            val client = okHttpClient.newBuilder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .addHeader("Authorization", "Bearer $token")
                        .addHeader("accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .build()

            val api = Retrofit.Builder()
                .baseUrl(TmdbApiService.BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(TmdbApiService::class.java)

            // Test by fetching trending movies
            api.getTrendingMovies()
            Resource.Success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error(e.message ?: "Connection failed")
        }
    }
}
