package com.example.mediamanager.wear.data.repository

import kotlinx.coroutines.flow.Flow

data class WearSettings(
    val radarrUrl: String = "",
    val radarrApiKey: String = "",
    val sonarrUrl: String = "",
    val sonarrApiKey: String = "",
    val bazarrUrl: String = "",
    val bazarrApiKey: String = "",
    val sabnzbdUrl: String = "",
    val sabnzbdApiKey: String = "",
    val radarrDefaultQualityProfileId: Int? = null,
    val radarrDefaultQualityProfileName: String = "",
    val radarrDefaultRootFolderPath: String = "",
    val sonarrDefaultQualityProfileId: Int? = null,
    val sonarrDefaultQualityProfileName: String = "",
    val sonarrDefaultRootFolderPath: String = "",
    val radarrDefaultsIncluded: Boolean = false,
    val sonarrDefaultsIncluded: Boolean = false
) {
    val isRadarrConfigured: Boolean
        get() = radarrUrl.isNotBlank() && radarrApiKey.isNotBlank()
    val isSonarrConfigured: Boolean
        get() = sonarrUrl.isNotBlank() && sonarrApiKey.isNotBlank()
    val isBazarrConfigured: Boolean
        get() = bazarrUrl.isNotBlank() && bazarrApiKey.isNotBlank()
    val isSabnzbdConfigured: Boolean
        get() = sabnzbdUrl.isNotBlank() && sabnzbdApiKey.isNotBlank()
    val isConfigured: Boolean
        get() = isRadarrConfigured || isSonarrConfigured || isBazarrConfigured || isSabnzbdConfigured

    fun hasAddDefaults(mediaType: String): Boolean = when (mediaType) {
        "movie" -> radarrDefaultQualityProfileId != null && radarrDefaultRootFolderPath.isNotBlank()
        "tv" -> sonarrDefaultQualityProfileId != null && sonarrDefaultRootFolderPath.isNotBlank()
        else -> false
    }

    fun defaultQualityProfileId(mediaType: String): Int? = when (mediaType) {
        "movie" -> radarrDefaultQualityProfileId
        "tv" -> sonarrDefaultQualityProfileId
        else -> null
    }

    fun defaultQualityProfileName(mediaType: String): String = when (mediaType) {
        "movie" -> radarrDefaultQualityProfileName
        "tv" -> sonarrDefaultQualityProfileName
        else -> ""
    }

    fun defaultRootFolderPath(mediaType: String): String = when (mediaType) {
        "movie" -> radarrDefaultRootFolderPath
        "tv" -> sonarrDefaultRootFolderPath
        else -> ""
    }
}

interface WearSettingsRepository {
    val settings: Flow<WearSettings>
    suspend fun updateSettings(settings: WearSettings)
    suspend fun saveAddDefaults(
        mediaType: String,
        qualityProfileId: Int,
        qualityProfileName: String,
        rootFolderPath: String
    )
}
