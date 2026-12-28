package com.example.mediamanager

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.request.CachePolicy
import com.example.mediamanager.alerts.AlertWorkScheduler
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.sync.WearSettingsSyncService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class MediaManagerApplication : Application(), ImageLoaderFactory {
    @Inject
    lateinit var wearSettingsSyncService: WearSettingsSyncService
    @Inject
    lateinit var okHttpClient: OkHttpClient
    @Inject
    lateinit var settingsDataStore: SettingsDataStore
    @Inject
    lateinit var alertWorkScheduler: AlertWorkScheduler

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var latestApiSettings: ApiSettings? = null

    override fun onCreate() {
        super.onCreate()
        wearSettingsSyncService.startSync()
        applicationScope.launch {
            settingsDataStore.apiSettings.collect { settings ->
                latestApiSettings = settings
            }
        }
        applicationScope.launch {
            val alertsEnabled = settingsDataStore.apiSettings.first().alertsEnabled
            if (alertsEnabled) {
                alertWorkScheduler.schedule()
            } else {
                alertWorkScheduler.cancel()
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val baseClient = if (::okHttpClient.isInitialized) okHttpClient else OkHttpClient()
        val imageClient = baseClient.newBuilder()
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val settings = currentApiSettings()
                val apiKey = settings?.let { resolveApiKeyForImageRequest(originalRequest.url, it) }
                val request = if (apiKey.isNullOrBlank()) {
                    originalRequest
                } else {
                    originalRequest.newBuilder()
                        .header("X-Api-Key", apiKey)
                        .build()
                }
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(imageClient)
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    private fun currentApiSettings(): ApiSettings? {
        if (!::settingsDataStore.isInitialized) return null
        return latestApiSettings ?: runBlocking(Dispatchers.IO) {
            settingsDataStore.apiSettings.first().also { latestApiSettings = it }
        }
    }

    private fun resolveApiKeyForImageRequest(url: HttpUrl, settings: ApiSettings): String? {
        return when {
            url.matchesBaseUrl(settings.radarrUrl) -> settings.radarrApiKey
            url.matchesBaseUrl(settings.sonarrUrl) -> settings.sonarrApiKey
            else -> null
        }
    }

    private fun HttpUrl.matchesBaseUrl(baseUrl: String): Boolean {
        val parsedBaseUrl = baseUrl.toHttpUrlOrNull() ?: return false
        if (scheme != parsedBaseUrl.scheme || host != parsedBaseUrl.host || port != parsedBaseUrl.port) {
            return false
        }

        val configuredPath = parsedBaseUrl.encodedPath.removeSuffix("/")
        return configuredPath.isEmpty() || encodedPath == configuredPath || encodedPath.startsWith("$configuredPath/")
    }
}
