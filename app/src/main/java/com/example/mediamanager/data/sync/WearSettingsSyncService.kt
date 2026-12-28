package com.example.mediamanager.data.sync

import android.content.Context
import android.util.Log
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WearSettingsSyncService @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var syncJob: Job? = null

    @Synchronized
    fun startSync() {
        if (syncJob?.isActive == true) return

        logDebug("Starting wear settings sync")
        syncJob = scope.launch {
            settingsDataStore.apiSettings
                .distinctUntilChangedBy {
                    listOf(it.radarrUrl, it.radarrApiKey, it.sonarrUrl, it.sonarrApiKey,
                        it.bazarrUrl, it.bazarrApiKey, it.sabnzbdUrl, it.sabnzbdApiKey,
                        it.movieAddDefaults.qualityProfileId,
                        it.movieAddDefaults.rootFolderPath, it.seriesAddDefaults.qualityProfileId,
                        it.seriesAddDefaults.rootFolderPath)
                }
                .retry { e ->
                    Log.e(TAG, "Settings sync flow failed; retrying...", e)
                    delay(RETRY_DELAY_MS)
                    true
                }
                .collect { settings ->
                    try {
                        logDebug("Settings changed, pushing to Data Layer: radarrUrl=${if (settings.radarrUrl.isNotEmpty()) "***" else "empty"}, sonarrUrl=${if (settings.sonarrUrl.isNotEmpty()) "***" else "empty"}")
                        val putDataMapRequest = PutDataMapRequest.create("/settings").apply {
                            populateDataMap(dataMap, settings)
                        }
                        val putDataRequest = putDataMapRequest.asPutDataRequest().setUrgent()
                        val result = Wearable.getDataClient(context).putDataItem(putDataRequest).await()
                        logDebug("Data item put successfully: ${result.uri}")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to sync settings to watch", e)
                    }
                }
        }
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    companion object {
        private const val TAG = "WearSettingsSync"
        private const val RETRY_DELAY_MS = 5000L

        internal fun populateDataMap(
            dataMap: DataMap,
            settings: ApiSettings,
            nowMillis: Long = System.currentTimeMillis()
        ) {
            dataMap.putString("radarrUrl", settings.radarrUrl)
            dataMap.putString("radarrApiKey", settings.radarrApiKey)
            dataMap.putString("sonarrUrl", settings.sonarrUrl)
            dataMap.putString("sonarrApiKey", settings.sonarrApiKey)
            dataMap.putString("bazarrUrl", settings.bazarrUrl)
            dataMap.putString("bazarrApiKey", settings.bazarrApiKey)
            dataMap.putString("sabnzbdUrl", settings.sabnzbdUrl)
            dataMap.putString("sabnzbdApiKey", settings.sabnzbdApiKey)
            // Only send default profile/root-folder keys when explicitly configured on phone so
            // syncing never wipes locally saved watch defaults.
            settings.movieAddDefaults.qualityProfileId?.takeIf { it > 0 }?.let {
                dataMap.putInt("radarrDefaultQualityProfileId", it)
            }
            settings.movieAddDefaults.rootFolderPath.trim().takeIf { it.isNotBlank() }?.let {
                dataMap.putString("radarrDefaultRootFolderPath", it)
            }
            settings.seriesAddDefaults.qualityProfileId?.takeIf { it > 0 }?.let {
                dataMap.putInt("sonarrDefaultQualityProfileId", it)
            }
            settings.seriesAddDefaults.rootFolderPath.trim().takeIf { it.isNotBlank() }?.let {
                dataMap.putString("sonarrDefaultRootFolderPath", it)
            }
            dataMap.putLong("timestamp", nowMillis)
        }
    }
}
