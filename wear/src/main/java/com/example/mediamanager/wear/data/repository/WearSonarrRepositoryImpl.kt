package com.example.mediamanager.wear.data.repository

import kotlinx.coroutines.CancellationException
import com.example.mediamanager.wear.data.api.WearSonarrApiService
import com.example.mediamanager.wear.data.dto.SeriesLookupDto
import com.example.mediamanager.wear.data.dto.WearAddSeriesRequest
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import com.example.mediamanager.wear.util.WearResource
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException

@Singleton
class WearSonarrRepositoryImpl @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsRepository: WearSettingsRepository
) : WearSonarrRepository {

    private var cachedBaseUrl: String? = null
    private var cachedApi: WearSonarrApiService? = null
    @Volatile
    private var cachedProfiles: TimedValue<List<WearQualityProfileDto>>? = null
    @Volatile
    private var cachedRootFolders: TimedValue<List<WearRootFolderDto>>? = null

    @Synchronized
    private fun getOrCreateApi(baseUrl: String): WearSonarrApiService {
        if (baseUrl == cachedBaseUrl && cachedApi != null) {
            return cachedApi!!
        }
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val api = Retrofit.Builder()
            .baseUrl(url)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(WearSonarrApiService::class.java)
        cachedBaseUrl = baseUrl
        cachedApi = api
        return api
    }

    private suspend fun getSettings(): WearSettings =
        withTimeoutOrNull(5000) { settingsRepository.settings.first() }
            ?: throw java.io.IOException("Timed out loading watch settings")

    private fun validateUrl(url: String): Boolean {
        return url.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))
    }

    private fun mapHttpError(code: Int, operation: String): String = when (code) {
        401 -> "Invalid API key"
        403 -> "Access forbidden - check API key permissions"
        404 -> "Service not found - check URL"
        409 -> "Already exists in library"
        500, 502, 503 -> "Server unavailable (HTTP $code)"
        else -> "$operation failed (HTTP $code)"
    }

    private fun mapException(e: Exception): String = when (e) {
        is SocketTimeoutException -> "Request timed out - server may be unreachable"
        is UnknownHostException -> "Cannot reach server - check URL"
        is SSLException -> "SSL/TLS error - check server certificate"
        is JsonSyntaxException -> "Invalid response from server"
        else -> e.message ?: "Unknown error"
    }

    private data class TimedValue<T>(
        val baseUrl: String,
        val apiKey: String,
        val createdAtMillis: Long,
        val data: T
    )

    private fun <T> TimedValue<T>?.isFreshFor(settings: WearSettings): Boolean {
        return this != null &&
            baseUrl == settings.sonarrUrl &&
            apiKey == settings.sonarrApiKey &&
            System.currentTimeMillis() - createdAtMillis < METADATA_CACHE_TTL_MS
    }

    override suspend fun lookupSeries(term: String): WearResource<List<SeriesLookupDto>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return WearResource.Error("Sonarr not configured")
            if (!validateUrl(settings.sonarrUrl)) return WearResource.Error("Invalid Sonarr URL - must start with http:// or https://")
            val response = getOrCreateApi(settings.sonarrUrl).lookupSeries(term, settings.sonarrApiKey)
            if (response.isSuccessful) {
                WearResource.Success(response.body() ?: emptyList())
            } else {
                WearResource.Error(mapHttpError(response.code(), "Lookup"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WearResource.Error(mapException(e))
        }
    }

    override suspend fun addSeries(
        title: String,
        tvdbId: Int,
        qualityProfileId: Int,
        rootFolderPath: String
    ): WearResource<SeriesLookupDto> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return WearResource.Error("Sonarr not configured")
            if (!validateUrl(settings.sonarrUrl)) return WearResource.Error("Invalid Sonarr URL - must start with http:// or https://")
            val request = WearAddSeriesRequest(
                title = title,
                tvdbId = tvdbId,
                qualityProfileId = qualityProfileId,
                rootFolderPath = rootFolderPath
            )
            val response = getOrCreateApi(settings.sonarrUrl).addSeries(request, settings.sonarrApiKey)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    WearResource.Success(body)
                } else {
                    WearResource.Error("Server returned empty response")
                }
            } else {
                WearResource.Error(mapHttpError(response.code(), "Add"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WearResource.Error(mapException(e))
        }
    }

    override suspend fun getQualityProfiles(): WearResource<List<WearQualityProfileDto>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return WearResource.Error("Sonarr not configured")
            if (!validateUrl(settings.sonarrUrl)) return WearResource.Error("Invalid Sonarr URL - must start with http:// or https://")
            cachedProfiles?.takeIf { it.isFreshFor(settings) }?.let {
                return WearResource.Success(it.data)
            }
            val response = getOrCreateApi(settings.sonarrUrl).getQualityProfiles(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val profiles = response.body() ?: emptyList()
                cachedProfiles = TimedValue(
                    baseUrl = settings.sonarrUrl,
                    apiKey = settings.sonarrApiKey,
                    createdAtMillis = System.currentTimeMillis(),
                    data = profiles
                )
                WearResource.Success(profiles)
            } else {
                WearResource.Error(mapHttpError(response.code(), "Quality profiles"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WearResource.Error(mapException(e))
        }
    }

    override suspend fun getRootFolders(): WearResource<List<WearRootFolderDto>> {
        return try {
            val settings = getSettings()
            if (!settings.isSonarrConfigured) return WearResource.Error("Sonarr not configured")
            if (!validateUrl(settings.sonarrUrl)) return WearResource.Error("Invalid Sonarr URL - must start with http:// or https://")
            cachedRootFolders?.takeIf { it.isFreshFor(settings) }?.let {
                return WearResource.Success(it.data)
            }
            val response = getOrCreateApi(settings.sonarrUrl).getRootFolders(settings.sonarrApiKey)
            if (response.isSuccessful) {
                val folders = response.body() ?: emptyList()
                cachedRootFolders = TimedValue(
                    baseUrl = settings.sonarrUrl,
                    apiKey = settings.sonarrApiKey,
                    createdAtMillis = System.currentTimeMillis(),
                    data = folders
                )
                WearResource.Success(folders)
            } else {
                WearResource.Error(mapHttpError(response.code(), "Root folders"))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WearResource.Error(mapException(e))
        }
    }

    companion object {
        private const val METADATA_CACHE_TTL_MS = 30 * 60 * 1000L
    }
}
