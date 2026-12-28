package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.local.datastore.ServiceInstance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val snapshots: OfflineLibraryStore
) : SettingsRepository {

    override val settings: Flow<ApiSettings> = settingsDataStore.apiSettings

    override suspend fun updateSonarrSettings(url: String, apiKey: String) {
        settingsDataStore.updateSonarrSettings(url, apiKey)
    }

    override suspend fun updateRadarrSettings(url: String, apiKey: String) {
        settingsDataStore.updateRadarrSettings(url, apiKey)
    }

    override suspend fun updateBazarrSettings(url: String, apiKey: String) {
        settingsDataStore.updateBazarrSettings(url, apiKey)
    }

    override suspend fun updateSabnzbdSettings(url: String, apiKey: String) {
        settingsDataStore.updateSabnzbdSettings(url, apiKey)
    }

    override suspend fun saveUnraidSettings(url: String, key: String, connected: Boolean?, expected: ApiSettings): Boolean =
        settingsDataStore.updateUnraidSettings(url, key, connected, expected)

    override suspend fun updateAllSettings(settings: ApiSettings) {
        settingsDataStore.updateAllSettings(settings)
    }

    override suspend fun clearAllSettings() {
        settingsDataStore.clearAllSettings()
        snapshots.clear()
    }

    override suspend fun getCurrentSettings(): ApiSettings {
        return settingsDataStore.apiSettings.first()
    }

    override suspend fun updateAlertsEnabled(enabled: Boolean) {
        settingsDataStore.updateAlertsEnabled(enabled)
    }

    override suspend fun updateMovieAddDefaults(defaults: MovieAddDefaults) {
        settingsDataStore.updateMovieAddDefaults(defaults)
    }

    override suspend fun updateSeriesAddDefaults(defaults: SeriesAddDefaults) {
        settingsDataStore.updateSeriesAddDefaults(defaults)
    }

    override suspend fun updateSonarrInstances(instances: List<ServiceInstance>, activeId: String) {
        settingsDataStore.updateSonarrInstances(instances, activeId)
    }

    override suspend fun updateRadarrInstances(instances: List<ServiceInstance>, activeId: String) {
        settingsDataStore.updateRadarrInstances(instances, activeId)
    }

    override suspend fun updateSonarrConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateSonarrConnectionStatus(connected)
    }

    override suspend fun updateRadarrConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateRadarrConnectionStatus(connected)
    }

    override suspend fun updateBazarrConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateBazarrConnectionStatus(connected)
    }

    override suspend fun updateSabnzbdConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateSabnzbdConnectionStatus(connected)
    }

    override suspend fun updateTmdbConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateTmdbConnectionStatus(connected)
    }

    override suspend fun updateUnraidConnectionStatus(connected: Boolean?) {
        settingsDataStore.updateUnraidConnectionStatus(connected)
    }
}
