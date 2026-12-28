package com.example.mediamanager.wear.data.repository

import kotlinx.coroutines.CancellationException
import com.example.mediamanager.wear.data.api.WearBazarrApiService
import com.example.mediamanager.wear.util.WearResource
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException

data class WearBazarrWantedCounts(
    val episodes: Int,
    val movies: Int
) {
    val total: Int get() = episodes + movies
}

@Singleton
class WearBazarrRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsRepository: WearSettingsRepository
) {
    @Volatile
    private var cachedService: WearBazarrApiService? = null
    @Volatile
    private var cachedBaseUrl: String? = null
    private val mutex = Mutex()

    private fun ensureTrailingSlash(url: String): String =
        if (url.endsWith("/")) url else "$url/"

    private fun isValidUrl(url: String): Boolean =
        url.startsWith("http://") || url.startsWith("https://")

    private fun mapHttpError(code: Int): String = when (code) {
        401 -> "Invalid Bazarr API key"
        403 -> "Bazarr access forbidden"
        404 -> "Bazarr not found - check the server URL"
        408 -> "Bazarr request timed out"
        429 -> "Bazarr is busy - try again shortly"
        in 500..599 -> "Bazarr is unavailable (HTTP $code)"
        else -> "Unable to load subtitles (HTTP $code)"
    }

    private fun mapException(exception: Exception): String = when (exception) {
        is SocketTimeoutException -> "Bazarr request timed out"
        is UnknownHostException -> "Cannot reach Bazarr - check the server URL"
        is SSLException -> "Bazarr certificate error"
        is JsonSyntaxException -> "Bazarr returned an invalid response"
        else -> exception.localizedMessage ?: "Unable to load subtitles"
    }

    private suspend fun getService(baseUrl: String): WearBazarrApiService {
        val normalized = ensureTrailingSlash(baseUrl)
        cachedService?.let { if (cachedBaseUrl == normalized) return it }
        return mutex.withLock {
            cachedService?.let { if (cachedBaseUrl == normalized) return@withLock it }
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(WearBazarrApiService::class.java)
                .also {
                    cachedService = it
                    cachedBaseUrl = normalized
                }
        }
    }

    suspend fun getWantedCounts(): WearResource<WearBazarrWantedCounts> {
        return try {
            val settings = withTimeoutOrNull(SETTINGS_TIMEOUT_MS) { settingsRepository.settings.first() }
                ?: return WearResource.Error("Timed out loading watch settings")
            if (!settings.isBazarrConfigured) {
                return WearResource.Error("Bazarr not configured")
            }
            if (!isValidUrl(settings.bazarrUrl)) {
                return WearResource.Error("Invalid Bazarr URL - use http:// or https://")
            }
            val api = getService(settings.bazarrUrl)
            val response = api.getWantedCounts(settings.bazarrApiKey)
            if (response.isSuccessful) {
                val body = response.body()
                WearResource.Success(
                    WearBazarrWantedCounts(
                        episodes = body?.episodes ?: 0,
                        movies = body?.movies ?: 0
                    )
                )
            } else {
                WearResource.Error(mapHttpError(response.code()))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WearResource.Error(mapException(e))
        }
    }

    private companion object {
        const val SETTINGS_TIMEOUT_MS = 5_000L
    }
}
