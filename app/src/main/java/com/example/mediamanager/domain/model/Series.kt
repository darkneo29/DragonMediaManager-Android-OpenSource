package com.example.mediamanager.domain.model

data class Series(
    val id: Int,
    val title: String,
    val status: String,
    val overview: String,
    val network: String,
    val year: Int,
    val posterUrl: String?,
    val bannerUrl: String?,
    val seasons: List<Season>,
    val monitored: Boolean,
    val path: String,
    val qualityProfileId: Int,
    val tvdbId: Int,
    val episodeCount: Int,
    val episodeFileCount: Int,
    val sizeOnDisk: Long,
    val nextAiring: String?,
    val firstAired: String?,
    val rootFolderPath: String = "",
    val seriesType: String = "standard",
    val seasonFolder: Boolean = true,
    val monitorNewItems: String = "all",
    val tags: List<Int> = emptyList(),
    /** ISO-8601 timestamp when the series was added to Sonarr. */
    val added: String? = null,
    val fanartUrl: String? = null
)

data class Season(
    val seasonNumber: Int,
    val monitored: Boolean,
    val episodeCount: Int,
    val episodeFileCount: Int,
    val percentComplete: Double
)
