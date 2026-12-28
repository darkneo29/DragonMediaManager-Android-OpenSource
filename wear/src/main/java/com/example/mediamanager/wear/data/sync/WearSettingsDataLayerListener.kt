package com.example.mediamanager.wear.data.sync

import android.util.Log
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

@AndroidEntryPoint
class WearSettingsDataLayerListener : WearableListenerService() {

    @Inject
    lateinit var settingsRepository: WearSettingsRepository

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        Log.d(TAG, "onDataChanged called with ${dataEvents.count} events")
        val pendingSettings = mutableListOf<WearSettings>()
        try {
            dataEvents.forEach { event ->
                Log.d(TAG, "Event type=${event.type}, path=${event.dataItem.uri.path}")
                if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == "/settings") {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val radarrDefaultProfileId = if (dataMap.containsKey("radarrDefaultQualityProfileId")) {
                        dataMap.getInt("radarrDefaultQualityProfileId")
                    } else null
                    val radarrDefaultRootFolder = dataMap.getString("radarrDefaultRootFolderPath", "").trim()
                    val sonarrDefaultProfileId = if (dataMap.containsKey("sonarrDefaultQualityProfileId")) {
                        dataMap.getInt("sonarrDefaultQualityProfileId")
                    } else null
                    val sonarrDefaultRootFolder = dataMap.getString("sonarrDefaultRootFolderPath", "").trim()

                    val settings = WearSettings(
                        radarrUrl = dataMap.getString("radarrUrl", ""),
                        radarrApiKey = dataMap.getString("radarrApiKey", ""),
                        sonarrUrl = dataMap.getString("sonarrUrl", ""),
                        sonarrApiKey = dataMap.getString("sonarrApiKey", ""),
                        bazarrUrl = dataMap.getString("bazarrUrl", ""),
                        bazarrApiKey = dataMap.getString("bazarrApiKey", ""),
                        sabnzbdUrl = dataMap.getString("sabnzbdUrl", ""),
                        sabnzbdApiKey = dataMap.getString("sabnzbdApiKey", ""),
                        radarrDefaultQualityProfileId = radarrDefaultProfileId,
                        radarrDefaultRootFolderPath = radarrDefaultRootFolder,
                        sonarrDefaultQualityProfileId = sonarrDefaultProfileId,
                        sonarrDefaultRootFolderPath = sonarrDefaultRootFolder,
                        radarrDefaultsIncluded = radarrDefaultProfileId != null || radarrDefaultRootFolder.isNotBlank(),
                        sonarrDefaultsIncluded = sonarrDefaultProfileId != null || sonarrDefaultRootFolder.isNotBlank()
                    )
                    Log.d(
                        TAG,
                        "Received settings: radarrUrl=${if (settings.radarrUrl.isNotEmpty()) "***" else "empty"}, sonarrUrl=${if (settings.sonarrUrl.isNotEmpty()) "***" else "empty"}"
                    )
                    pendingSettings += settings
                }
            }
        } finally {
            dataEvents.release()
        }

        if (pendingSettings.isEmpty()) return

        // Persist synchronously before returning from onDataChanged so WearableListenerService
        // lifecycle teardown (onDestroy) never cancels the DataStore write mid-flight.
        runBlocking(Dispatchers.IO) {
            try {
                withTimeout(SETTINGS_PERSIST_TIMEOUT_MS) {
                    pendingSettings.forEach { settings ->
                        settingsRepository.updateSettings(settings)
                    }
                }
                Log.d(TAG, "Settings saved to DataStore")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save settings to DataStore", e)
            }
        }
    }

    companion object {
        private const val TAG = "WearSettingsListener"
        private const val SETTINGS_PERSIST_TIMEOUT_MS = 5_000L
    }
}
