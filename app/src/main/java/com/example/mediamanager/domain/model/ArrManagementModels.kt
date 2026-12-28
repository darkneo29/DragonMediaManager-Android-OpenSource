package com.example.mediamanager.domain.model

data class RadarrCollection(
    val id: Int,
    val title: String,
    val overview: String,
    val monitored: Boolean,
    val qualityProfileId: Int,
    val rootFolderPath: String,
    val movieCount: Int,
    val missingMovies: Int = 0,
    val searchOnAdd: Boolean = false
)

data class ManualImportItem(
    val service: ArrService,
    val path: String,
    val name: String,
    val size: Long,
    val mediaId: Int?,
    val mediaTitle: String,
    val seasonNumber: Int?,
    val episodeNumbers: List<Int>,
    val quality: String,
    val rejections: List<String>
)

data class ArrServiceConfig(
    val service: ArrService,
    val kind: ConfigKind,
    val id: Int,
    val name: String,
    val implementation: String,
    val protocol: String,
    val enabled: Boolean,
    val priority: Int,
    val supportsRss: Boolean,
    val supportsAutomaticSearch: Boolean,
    val supportsInteractiveSearch: Boolean
)

enum class ArrService(val label: String) {
    RADARR("Radarr"),
    SONARR("Sonarr")
}

enum class ConfigKind {
    INDEXER,
    DOWNLOAD_CLIENT
}
