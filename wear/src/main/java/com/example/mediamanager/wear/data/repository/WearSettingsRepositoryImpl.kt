package com.example.mediamanager.wear.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WearSettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : WearSettingsRepository {

    private object Keys {
        val RADARR_URL = stringPreferencesKey("wear_radarr_url")
        val RADARR_API_KEY = stringPreferencesKey("wear_radarr_api_key")
        val SONARR_URL = stringPreferencesKey("wear_sonarr_url")
        val SONARR_API_KEY = stringPreferencesKey("wear_sonarr_api_key")
        val BAZARR_URL = stringPreferencesKey("wear_bazarr_url")
        val BAZARR_API_KEY = stringPreferencesKey("wear_bazarr_api_key")
        val SABNZBD_URL = stringPreferencesKey("wear_sabnzbd_url")
        val SABNZBD_API_KEY = stringPreferencesKey("wear_sabnzbd_api_key")
        val RADARR_DEFAULT_QUALITY_PROFILE_ID = intPreferencesKey("wear_radarr_default_quality_profile_id")
        val RADARR_DEFAULT_QUALITY_PROFILE_NAME = stringPreferencesKey("wear_radarr_default_quality_profile_name")
        val RADARR_DEFAULT_ROOT_FOLDER_PATH = stringPreferencesKey("wear_radarr_default_root_folder_path")
        val SONARR_DEFAULT_QUALITY_PROFILE_ID = intPreferencesKey("wear_sonarr_default_quality_profile_id")
        val SONARR_DEFAULT_QUALITY_PROFILE_NAME = stringPreferencesKey("wear_sonarr_default_quality_profile_name")
        val SONARR_DEFAULT_ROOT_FOLDER_PATH = stringPreferencesKey("wear_sonarr_default_root_folder_path")
    }

    override val settings: Flow<WearSettings> = dataStore.data.map { prefs ->
        WearSettings(
            radarrUrl = prefs[Keys.RADARR_URL] ?: "",
            radarrApiKey = prefs[Keys.RADARR_API_KEY] ?: "",
            sonarrUrl = prefs[Keys.SONARR_URL] ?: "",
            sonarrApiKey = prefs[Keys.SONARR_API_KEY] ?: "",
            bazarrUrl = prefs[Keys.BAZARR_URL] ?: "",
            bazarrApiKey = prefs[Keys.BAZARR_API_KEY] ?: "",
            sabnzbdUrl = prefs[Keys.SABNZBD_URL] ?: "",
            sabnzbdApiKey = prefs[Keys.SABNZBD_API_KEY] ?: "",
            radarrDefaultQualityProfileId = prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_ID],
            radarrDefaultQualityProfileName = prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_NAME] ?: "",
            radarrDefaultRootFolderPath = prefs[Keys.RADARR_DEFAULT_ROOT_FOLDER_PATH] ?: "",
            sonarrDefaultQualityProfileId = prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_ID],
            sonarrDefaultQualityProfileName = prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_NAME] ?: "",
            sonarrDefaultRootFolderPath = prefs[Keys.SONARR_DEFAULT_ROOT_FOLDER_PATH] ?: ""
        )
    }

    /** Updates phone-synced server settings and add defaults. */
    override suspend fun updateSettings(settings: WearSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.RADARR_URL] = settings.radarrUrl
            prefs[Keys.RADARR_API_KEY] = settings.radarrApiKey
            prefs[Keys.SONARR_URL] = settings.sonarrUrl
            prefs[Keys.SONARR_API_KEY] = settings.sonarrApiKey
            prefs[Keys.BAZARR_URL] = settings.bazarrUrl
            prefs[Keys.BAZARR_API_KEY] = settings.bazarrApiKey
            prefs[Keys.SABNZBD_URL] = settings.sabnzbdUrl
            prefs[Keys.SABNZBD_API_KEY] = settings.sabnzbdApiKey
            if (settings.radarrDefaultsIncluded) {
                val profileId = settings.radarrDefaultQualityProfileId
                if (profileId != null) {
                    if (prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_ID] != profileId) {
                        if (settings.radarrDefaultQualityProfileName.isNotBlank()) {
                            prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_NAME] = settings.radarrDefaultQualityProfileName
                        } else {
                            prefs.remove(Keys.RADARR_DEFAULT_QUALITY_PROFILE_NAME)
                        }
                    } else if (settings.radarrDefaultQualityProfileName.isNotBlank()) {
                        prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_NAME] = settings.radarrDefaultQualityProfileName
                    }
                    prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_ID] = profileId
                }

                if (settings.radarrDefaultRootFolderPath.isNotBlank()) {
                    prefs[Keys.RADARR_DEFAULT_ROOT_FOLDER_PATH] = settings.radarrDefaultRootFolderPath
                }
            }
            if (settings.sonarrDefaultsIncluded) {
                val profileId = settings.sonarrDefaultQualityProfileId
                if (profileId != null) {
                    if (prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_ID] != profileId) {
                        if (settings.sonarrDefaultQualityProfileName.isNotBlank()) {
                            prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_NAME] = settings.sonarrDefaultQualityProfileName
                        } else {
                            prefs.remove(Keys.SONARR_DEFAULT_QUALITY_PROFILE_NAME)
                        }
                    } else if (settings.sonarrDefaultQualityProfileName.isNotBlank()) {
                        prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_NAME] = settings.sonarrDefaultQualityProfileName
                    }
                    prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_ID] = profileId
                }

                if (settings.sonarrDefaultRootFolderPath.isNotBlank()) {
                    prefs[Keys.SONARR_DEFAULT_ROOT_FOLDER_PATH] = settings.sonarrDefaultRootFolderPath
                }
            }
        }
    }

    override suspend fun saveAddDefaults(
        mediaType: String,
        qualityProfileId: Int,
        qualityProfileName: String,
        rootFolderPath: String
    ) {
        dataStore.edit { prefs ->
            when (mediaType) {
                "movie" -> {
                    prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_ID] = qualityProfileId
                    prefs[Keys.RADARR_DEFAULT_QUALITY_PROFILE_NAME] = qualityProfileName
                    prefs[Keys.RADARR_DEFAULT_ROOT_FOLDER_PATH] = rootFolderPath
                }
                "tv" -> {
                    prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_ID] = qualityProfileId
                    prefs[Keys.SONARR_DEFAULT_QUALITY_PROFILE_NAME] = qualityProfileName
                    prefs[Keys.SONARR_DEFAULT_ROOT_FOLDER_PATH] = rootFolderPath
                }
            }
        }
    }
}
