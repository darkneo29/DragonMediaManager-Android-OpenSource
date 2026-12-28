package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import com.example.mediamanager.data.local.datastore.ServiceInstance
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<ApiSettings>

    suspend fun updateSonarrSettings(url: String, apiKey: String)
    suspend fun updateRadarrSettings(url: String, apiKey: String)
    suspend fun updateBazarrSettings(url: String, apiKey: String)
    suspend fun updateSabnzbdSettings(url: String, apiKey: String)
    suspend fun saveUnraidSettings(url: String, key: String, connected: Boolean?, expected: ApiSettings): Boolean
    suspend fun updateAllSettings(settings: ApiSettings)
    suspend fun clearAllSettings()
    suspend fun getCurrentSettings(): ApiSettings
    suspend fun updateAlertsEnabled(enabled: Boolean)
    suspend fun updateMovieAddDefaults(defaults: MovieAddDefaults)
    suspend fun updateSeriesAddDefaults(defaults: SeriesAddDefaults)
    suspend fun updateSonarrInstances(instances: List<ServiceInstance>, activeId: String)
    suspend fun updateRadarrInstances(instances: List<ServiceInstance>, activeId: String)

    // Connection status persistence
    suspend fun updateSonarrConnectionStatus(connected: Boolean?)
    suspend fun updateRadarrConnectionStatus(connected: Boolean?)
    suspend fun updateBazarrConnectionStatus(connected: Boolean?)
    suspend fun updateSabnzbdConnectionStatus(connected: Boolean?)
    suspend fun updateTmdbConnectionStatus(connected: Boolean?)
    suspend fun updateUnraidConnectionStatus(connected: Boolean?)
}
