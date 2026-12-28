package com.example.mediamanager.data.repository

import kotlinx.coroutines.CancellationException
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.SabnzbdApiService
import com.example.mediamanager.domain.mapper.toDomain
import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.domain.model.QueueStatus
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.util.toApiError
import com.example.mediamanager.data.remote.dto.sabnzbd.ApiResultDto
import retrofit2.Response
import com.example.mediamanager.util.Resource
import com.example.mediamanager.util.ensureTrailingSlash
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SabnzbdRepositoryImpl @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val settingsDataStore: SettingsDataStore
) : SabnzbdRepository {

    // Cached API service - recreated only when base URL changes
    @Volatile
    private var cachedService: Pair<String, SabnzbdApiService>? = null

    private fun buildApiService(normalizedUrl: String): SabnzbdApiService =
        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(SabnzbdApiService::class.java)

    private fun createApiService(baseUrl: String): SabnzbdApiService {
        val normalizedUrl = baseUrl.trim().ensureTrailingSlash()
        cachedService?.let { (url, service) ->
            if (url == normalizedUrl) return service
        }
        val service = buildApiService(normalizedUrl)
        cachedService = normalizedUrl to service
        return service
    }

    private suspend fun getSettings() = settingsDataStore.apiSettings.first()

    override suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean> {
        return try {
            if (baseUrl.isBlank() || apiKey.isBlank()) {
                return Resource.Error("URL and API key are required")
            }
            val apiService = buildApiService(baseUrl.trim().ensureTrailingSlash())
            val response = apiService.getVersion(apiKey = apiKey)
            if (response.isSuccessful && response.body()?.version != null) {
                Resource.Success(true)
            } else {
                Resource.Error("Connection failed: ${response.code()}")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Connection failed: ${e.localizedMessage}")
        }
    }

    override suspend fun getQueue(): Resource<QueueStatus> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.getQueue(apiKey = settings.sabnzbdApiKey)
            if (response.isSuccessful) {
                response.body()?.queue?.let {
                    Resource.Success(it.toDomain())
                } ?: Resource.Error("Failed to fetch queue")
            } else {
                Resource.Error("Failed to fetch queue: ${response.code()}")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch queue: ${e.localizedMessage}")
        }
    }

    override suspend fun getHistory(limit: Int): Resource<List<HistoryItem>> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.getHistory(apiKey = settings.sabnzbdApiKey, limit = limit)
            if (response.isSuccessful) {
                val history = response.body()?.history?.slots?.map { it.toDomain() } ?: emptyList()
                Resource.Success(history)
            } else {
                Resource.Error("Failed to fetch history: ${response.code()}")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to fetch history: ${e.localizedMessage}")
        }
    }

    override suspend fun pauseQueue(): Resource<Boolean> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.pauseQueue(apiKey = settings.sabnzbdApiKey)
            response.toActionResult("Failed to pause queue")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to pause queue: ${e.localizedMessage}")
        }
    }

    override suspend fun resumeQueue(): Resource<Boolean> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.resumeQueue(apiKey = settings.sabnzbdApiKey)
            response.toActionResult("Failed to resume queue")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to resume queue: ${e.localizedMessage}")
        }
    }

    override suspend fun pauseDownload(nzoId: String): Resource<Boolean> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.pauseDownload(nzoId = nzoId, apiKey = settings.sabnzbdApiKey)
            response.toActionResult("Failed to pause download")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to pause download: ${e.localizedMessage}")
        }
    }

    override suspend fun resumeDownload(nzoId: String): Resource<Boolean> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.resumeDownload(nzoId = nzoId, apiKey = settings.sabnzbdApiKey)
            response.toActionResult("Failed to resume download")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to resume download: ${e.localizedMessage}")
        }
    }

    override suspend fun deleteDownload(nzoId: String, deleteFiles: Boolean): Resource<Boolean> {
        return try {
            val settings = getSettings()
            if (!settings.isSabnzbdConfigured) {
                return Resource.Error("SABnzbd is not configured")
            }
            val apiService = createApiService(settings.sabnzbdUrl)
            val response = apiService.deleteDownload(
                nzoId = nzoId,
                deleteFiles = if (deleteFiles) 1 else 0,
                apiKey = settings.sabnzbdApiKey
            )
            response.toActionResult("Failed to delete download")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Failed to delete download: ${e.localizedMessage}")
        }
    }

    // Downloads screen additions

    private suspend fun <T> withSab(
        failure: String,
        block: suspend (SabnzbdApiService, String) -> Resource<T>
    ): Resource<T> = try {
        val settings = getSettings()
        if (!settings.isSabnzbdConfigured) {
            Resource.Error("SABnzbd is not configured")
        } else {
            block(createApiService(settings.sabnzbdUrl), settings.sabnzbdApiKey)
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("$failure: ${e.localizedMessage}")
    }

    override suspend fun setSpeedLimit(percent: Int): Resource<Boolean> {
        if (percent !in 0..100) return Resource.Error("Speed limit must be between 0 and 100 percent.")
        return withSab("Failed to update speed limit") { api, key ->
            api.setSpeedLimit(percent = percent, apiKey = key).toActionResult("Failed to update speed limit")
        }
    }

    override suspend fun deleteHistoryItem(nzoId: String): Resource<Boolean> =
        withSab("Failed to delete history item") { api, key ->
            api.deleteHistoryItem(nzoId = nzoId, apiKey = key).toActionResult("Failed to delete history item")
        }

    override suspend fun clearHistory(): Resource<Boolean> =
        withSab("Failed to clear history") { api, key ->
            api.clearHistory(apiKey = key).toActionResult("Failed to clear history")
        }

    override suspend fun getWarnings(): Resource<List<SabWarning>> =
        withSab("Failed to fetch warnings") { api, key ->
            val response = api.getWarnings(apiKey = key)
            val body = response.body()
            if (response.isSuccessful && body != null) Resource.Success(body.toDomain())
            else Resource.Error(response.toApiError("Failed to fetch warnings"))
        }

    override suspend fun clearWarnings(): Resource<Boolean> =
        withSab("Failed to clear warnings") { api, key ->
            api.clearWarnings(apiKey = key).toActionResult("Failed to clear warnings")
        }
}

internal fun Response<ApiResultDto>.toActionResult(failure: String): Resource<Boolean> {
    if (!isSuccessful) return Resource.Error(toApiError(failure))
    val result = body()
    return if (result?.status == true) {
        Resource.Success(true)
    } else {
        Resource.Error(result?.error?.takeIf { it.isNotBlank() } ?: failure)
    }
}
