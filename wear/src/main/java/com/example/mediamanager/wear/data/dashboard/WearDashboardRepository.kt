package com.example.mediamanager.wear.data.dashboard

import com.example.mediamanager.wear.data.api.WearRadarrApiService
import com.example.mediamanager.wear.data.api.WearSabnzbdApiService
import com.example.mediamanager.wear.data.api.WearSonarrApiService
import com.example.mediamanager.wear.data.dto.WearRadarrCalendarDto
import com.example.mediamanager.wear.data.dto.WearSonarrCalendarDto
import com.example.mediamanager.wear.data.repository.WearBazarrRepository
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.util.RetryInterceptor
import com.example.mediamanager.wear.util.WearResource
import com.google.gson.Gson
import com.google.gson.JsonParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException

/**
 * Builds the iOS-style watch dashboard by talking to each configured server directly
 * (the Android watch has no phone relay). Library counts are cached for 15 minutes;
 * downloads and upcoming are fetched on every refresh.
 */
@Singleton
class WearDashboardRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsRepository: WearSettingsRepository,
    private val bazarrRepository: WearBazarrRepository
) {
    private val _snapshot = MutableStateFlow(WearDashboardSnapshot())
    val snapshot: StateFlow<WearDashboardSnapshot> = _snapshot.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val refreshMutex = Mutex()
    private val apis = ConcurrentHashMap<String, Any>()
    private val libraryApis = ConcurrentHashMap<String, Any>()

    // Avoid retrying massive /api/v3/movie and /api/v3/series payloads over the watch bridge.
    private val libraryOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()
    }

    private data class LibraryCounts(
        val key: List<String>,
        val createdAtMillis: Long,
        val movies: Result<Int>?,
        val shows: Result<Int>?
    )

    private data class BazarrStatus(
        val serviceResult: Result<String>?,
        val missingCount: Int?
    )

    @Volatile
    private var libraryCache: LibraryCounts? = null

    @Volatile
    private var libraryInvalidated: Boolean = false

    /** Invalidates cached library counts so the next dashboard resume/refresh reflects added items. */
    fun invalidateLibraryCache() {
        libraryCache = null
        libraryInvalidated = true
    }

    /**
     * Full refresh. Normal callers coalesce if a refresh is already running; forced refreshes
     * wait for the in-flight refresh to finish so settings/library changes are never dropped.
     */
    suspend fun refresh(forceLibrary: Boolean = false) {
        if (forceLibrary) {
            refreshMutex.withLock {
                performRefresh(forceLibrary = true)
            }
            return
        }
        if (!refreshMutex.tryLock()) return
        try {
            performRefresh(forceLibrary = false)
        } finally {
            refreshMutex.unlock()
        }
    }

    private suspend fun performRefresh(forceLibrary: Boolean) {
        try {
            _isRefreshing.value = true
            val settings = loadSettings() ?: return
            val shouldForceLibrary = forceLibrary || libraryInvalidated
            coroutineScope {
                val downloads = async { fetchDownloads(settings) }
                val upcoming = async { fetchUpcoming(settings) }
                val library = async { fetchLibrary(settings, shouldForceLibrary) }
                val bazarr = async { fetchBazarrStatus(settings) }

                val counts = library.await()
                libraryInvalidated = false
                val downloadSummary = downloads.await()
                val (upcomingItems, upcomingError) = upcoming.await()
                val bazarrStatus = bazarr.await()
                val services = WearDashboardMapper.serviceSummaries(
                    settings = settings,
                    radarr = counts.movies?.map { "$it movies" },
                    sonarr = counts.shows?.map { "$it shows" },
                    sabnzbd = downloadSummary.toServiceResult(),
                    bazarr = bazarrStatus.serviceResult
                )
                _snapshot.value = WearDashboardSnapshot(
                    generatedAtMillis = System.currentTimeMillis(),
                    movieCount = counts.movies?.getOrNull(),
                    showCount = counts.shows?.getOrNull(),
                    subtitleMissingCount = bazarrStatus.missingCount,
                    services = services,
                    downloads = downloadSummary,
                    upcoming = upcomingItems,
                    upcomingError = upcomingError
                )
            }
        } finally {
            _isRefreshing.value = false
        }
    }

    /** Refreshes when the snapshot is missing, invalidated, or older than [maxAgeMillis]. */
    suspend fun refreshIfStale(maxAgeMillis: Long) {
        val generatedAt = _snapshot.value.generatedAtMillis
        val invalidated = libraryInvalidated
        if (invalidated || generatedAt == null || System.currentTimeMillis() - generatedAt > maxAgeMillis) {
            refresh(forceLibrary = invalidated)
        }
    }

    /** Lightweight refresh used by the Downloads screen's 10 s polling loop. */
    suspend fun refreshDownloads() {
        val settings = loadSettings() ?: return
        val downloads = fetchDownloads(settings)
        _snapshot.update { current ->
            current.copy(
                downloads = downloads,
                services = current.services.map { service ->
                    if (service.id != "sabnzbd") service
                    else WearDashboardMapper.serviceSummaries(
                        settings, null, null, downloads.toServiceResult(), null
                    ).first { it.id == "sabnzbd" }
                }
            )
        }
    }

    suspend fun setQueuePaused(paused: Boolean): WearResource<Unit> {
        val settings = loadSettings() ?: return WearResource.Error("Watch settings unavailable")
        if (!settings.isSabnzbdConfigured) return WearResource.Error("SABnzbd not configured")
        val result = call {
            val api = api(settings.sabnzbdUrl, WearSabnzbdApiService::class.java)
            if (paused) api.pauseQueue(settings.sabnzbdApiKey) else api.resumeQueue(settings.sabnzbdApiKey)
        }
        val action = result.getOrElse { return WearResource.Error(it.message ?: "Request failed") }
        if (action.status == false) return WearResource.Error(action.error ?: "SABnzbd rejected the request")
        refreshDownloads()
        return WearResource.Success(Unit)
    }

    private suspend fun loadSettings(): WearSettings? =
        withTimeoutOrNull(SETTINGS_TIMEOUT_MS) { settingsRepository.settings.first() }

    private suspend fun fetchDownloads(settings: WearSettings): WearDownloadsSummary {
        if (!settings.isSabnzbdConfigured) return WearDownloadsSummary.NotConfigured
        val result = call {
            api(settings.sabnzbdUrl, WearSabnzbdApiService::class.java).getQueue(settings.sabnzbdApiKey)
        }
        return result.fold(
            onSuccess = { body ->
                if (body.error != null) {
                    WearDownloadsSummary(isConfigured = true, errorMessage = body.error)
                } else {
                    WearDashboardMapper.downloadsFromQueue(body.queue)
                }
            },
            onFailure = { WearDownloadsSummary(isConfigured = true, errorMessage = it.message ?: "Unavailable") }
        )
    }

    private suspend fun fetchUpcoming(settings: WearSettings): Pair<List<WearUpcomingItem>, String?> =
        coroutineScope {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            // Query one extra day on each side so UTC timestamps near midnight are not missed.
            val start = today.minusDays(1).toString()
            val end = today.plusDays(WearDashboardMapper.UPCOMING_WINDOW_DAYS + 1).toString()

            val movies = async {
                if (!settings.isRadarrConfigured) Result.success(emptyList<WearRadarrCalendarDto>())
                else call {
                    api(settings.radarrUrl, WearRadarrApiService::class.java)
                        .getCalendar(start, end, settings.radarrApiKey)
                }
            }
            val episodes = async {
                if (!settings.isSonarrConfigured) Result.success(emptyList<WearSonarrCalendarDto>())
                else call {
                    api(settings.sonarrUrl, WearSonarrApiService::class.java)
                        .getCalendar(start, end, settings.sonarrApiKey)
                }
            }
            val movieResult = movies.await()
            val episodeResult = episodes.await()
            val items = WearDashboardMapper.upcomingFromCalendars(
                movies = movieResult.getOrDefault(emptyList()),
                episodes = episodeResult.getOrDefault(emptyList()),
                today = today,
                zone = zone
            )
            val error = when {
                movieResult.isFailure && episodeResult.isFailure -> "Calendars unavailable"
                movieResult.isFailure -> "Radarr calendar unavailable"
                episodeResult.isFailure -> "Sonarr calendar unavailable"
                else -> null
            }
            items to error
        }

    private suspend fun fetchLibrary(settings: WearSettings, force: Boolean): LibraryCounts = coroutineScope {
        val key = listOf(settings.radarrUrl, settings.radarrApiKey, settings.sonarrUrl, settings.sonarrApiKey)
        val now = System.currentTimeMillis()
        val cached = libraryCache?.takeIf { it.key == key && now - it.createdAtMillis < LIBRARY_CACHE_TTL_MS }
        if (!force && cached != null) {
            val complete = cached.movies?.isSuccess != false && cached.shows?.isSuccess != false
            if (complete) return@coroutineScope cached
        }
        val reuseCachedMovies = !force && cached?.movies?.isSuccess == true
        val reuseCachedShows = !force && cached?.shows?.isSuccess == true

        val movies = async {
            when {
                !settings.isRadarrConfigured -> null
                reuseCachedMovies -> cached?.movies
                else -> call {
                    libraryApi(settings.radarrUrl, WearRadarrApiService::class.java)
                        .getMovies(settings.radarrApiKey)
                }.map { it.size }
            }
        }
        val shows = async {
            when {
                !settings.isSonarrConfigured -> null
                reuseCachedShows -> cached?.shows
                else -> call {
                    libraryApi(settings.sonarrUrl, WearSonarrApiService::class.java)
                        .getSeries(settings.sonarrApiKey)
                }.map { it.size }
            }
        }
        LibraryCounts(key, now, movies.await(), shows.await()).also { libraryCache = it }
    }

    private suspend fun fetchBazarrStatus(settings: WearSettings): BazarrStatus {
        if (!settings.isBazarrConfigured) return BazarrStatus(serviceResult = null, missingCount = null)
        return when (val result = bazarrRepository.getWantedCounts()) {
            is WearResource.Success -> BazarrStatus(
                serviceResult = Result.success(
                    if (result.data.total == 0) "All caught up" else "${result.data.total} missing subtitles"
                ),
                missingCount = result.data.total
            )
            is WearResource.Error -> BazarrStatus(
                serviceResult = Result.failure(IOException(result.message)),
                missingCount = null
            )
            is WearResource.Loading -> BazarrStatus(serviceResult = null, missingCount = null)
        }
    }

    private fun WearDownloadsSummary.toServiceResult(): Result<String>? = when {
        !isConfigured -> null
        errorMessage != null -> Result.failure(IOException(errorMessage))
        else -> Result.success(statusText)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> api(baseUrl: String, type: Class<T>): T =
        cachedApi(apis, okHttpClient, baseUrl, type)

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> libraryApi(baseUrl: String, type: Class<T>): T =
        cachedApi(libraryApis, libraryOkHttpClient, baseUrl, type)

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> cachedApi(
        cache: ConcurrentHashMap<String, Any>,
        client: OkHttpClient,
        baseUrl: String,
        type: Class<T>
    ): T {
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "Invalid URL - must start with http:// or https://"
        }
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return cache.computeIfAbsent("${type.name}|$normalized") {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(type)
        } as T
    }

    private suspend fun <T> call(block: suspend () -> Response<T>): Result<T> = try {
        val response = block()
        val body = response.body()
        when {
            !response.isSuccessful -> Result.failure(IOException(httpMessage(response.code())))
            body == null -> Result.failure(IOException("Empty response"))
            else -> Result.success(body)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IOException(exceptionMessage(e), e))
    }

    private fun httpMessage(code: Int): String = when (code) {
        401 -> "Invalid API key"
        403 -> "Access forbidden"
        404 -> "Not found - check URL"
        in 500..599 -> "Server unavailable"
        else -> "HTTP $code"
    }

    private fun exceptionMessage(e: Exception): String = when (e) {
        is SocketTimeoutException -> "Timed out"
        is UnknownHostException -> "Cannot reach server"
        is SSLException -> "Certificate error"
        is JsonParseException -> "Invalid response"
        is IllegalArgumentException -> e.message ?: "Invalid URL"
        else -> e.message ?: "Unavailable"
    }

    companion object {
        private const val SETTINGS_TIMEOUT_MS = 5_000L
        private const val LIBRARY_CACHE_TTL_MS = 15 * 60 * 1000L
    }
}
