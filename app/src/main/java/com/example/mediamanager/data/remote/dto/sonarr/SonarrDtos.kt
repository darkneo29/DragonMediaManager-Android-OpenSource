package com.example.mediamanager.data.remote.dto.sonarr

import com.google.gson.annotations.SerializedName

data class SystemStatusDto(
    @SerializedName("version") val version: String,
    @SerializedName("appName") val appName: String?
)

data class SeriesDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("sortTitle") val sortTitle: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("network") val network: String?,
    @SerializedName("airTime") val airTime: String?,
    @SerializedName("images") val images: List<ImageDto>?,
    @SerializedName("seasons") val seasons: List<SeasonDto>?,
    @SerializedName("year") val year: Int?,
    @SerializedName("path") val path: String?,
    @SerializedName("qualityProfileId") val qualityProfileId: Int?,
    @SerializedName("seasonFolder") val seasonFolder: Boolean?,
    @SerializedName("monitored") val monitored: Boolean?,
    @SerializedName("tvdbId") val tvdbId: Int?,
    @SerializedName("tvRageId") val tvRageId: Int?,
    @SerializedName("tvMazeId") val tvMazeId: Int?,
    @SerializedName("imdbId") val imdbId: String?,
    @SerializedName("titleSlug") val titleSlug: String?,
    @SerializedName("rootFolderPath") val rootFolderPath: String?,
    @SerializedName("genres") val genres: List<String>?,
    @SerializedName("tags") val tags: List<Int>?,
    @SerializedName("added") val added: String?,
    @SerializedName("statistics") val statistics: StatisticsDto?,
    @SerializedName("nextAiring") val nextAiring: String?,
    @SerializedName("firstAired") val firstAired: String?,
    @SerializedName("seriesType") val seriesType: String?,
    @SerializedName("monitorNewItems") val monitorNewItems: String?
)

data class ImageDto(
    @SerializedName("coverType") val coverType: String?,
    @SerializedName("url") val url: String?,
    @SerializedName("remoteUrl") val remoteUrl: String?
)

data class SeasonDto(
    @SerializedName("seasonNumber") val seasonNumber: Int,
    @SerializedName("monitored") val monitored: Boolean?,
    @SerializedName("statistics") val statistics: SeasonStatisticsDto?
)

data class SeasonStatisticsDto(
    @SerializedName("episodeFileCount") val episodeFileCount: Int?,
    @SerializedName("episodeCount") val episodeCount: Int?,
    @SerializedName("totalEpisodeCount") val totalEpisodeCount: Int?,
    @SerializedName("sizeOnDisk") val sizeOnDisk: Long?,
    @SerializedName("percentOfEpisodes") val percentOfEpisodes: Double?
)

data class StatisticsDto(
    @SerializedName("seasonCount") val seasonCount: Int?,
    @SerializedName("episodeFileCount") val episodeFileCount: Int?,
    @SerializedName("episodeCount") val episodeCount: Int?,
    @SerializedName("totalEpisodeCount") val totalEpisodeCount: Int?,
    @SerializedName("sizeOnDisk") val sizeOnDisk: Long?,
    @SerializedName("percentOfEpisodes") val percentOfEpisodes: Double?
)

data class QualityProfileDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class RootFolderDto(
    @SerializedName("id") val id: Int,
    @SerializedName("path") val path: String,
    @SerializedName("freeSpace") val freeSpace: Long?
)

data class TagDto(
    @SerializedName("id") val id: Int,
    @SerializedName("label") val label: String
)

data class AddSeriesRequest(
    @SerializedName("title") val title: String,
    @SerializedName("tvdbId") val tvdbId: Int,
    @SerializedName("qualityProfileId") val qualityProfileId: Int,
    @SerializedName("rootFolderPath") val rootFolderPath: String,
    @SerializedName("seriesType") val seriesType: String = "standard",
    @SerializedName("seasonFolder") val seasonFolder: Boolean = true,
    @SerializedName("monitored") val monitored: Boolean = true,
    @SerializedName("monitorNewItems") val monitorNewItems: String = "all",
    @SerializedName("tags") val tags: List<Int> = emptyList(),
    @SerializedName("addOptions") val addOptions: AddSeriesOptions = AddSeriesOptions()
)

data class AddSeriesOptions(
    @SerializedName("monitor") val monitor: String = "all",
    @SerializedName("searchForMissingEpisodes") val searchForMissingEpisodes: Boolean = true,
    @SerializedName("searchForCutoffUnmetEpisodes") val searchForCutoffUnmetEpisodes: Boolean = false
)

data class QueueResponseDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<QueueItemDto>?
)

data class QueueItemDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("size") val size: Long?,
    @SerializedName("sizeleft") val sizeleft: Long?,
    @SerializedName("timeleft") val timeleft: String?,
    @SerializedName("estimatedCompletionTime") val estimatedCompletionTime: String?,
    @SerializedName("seriesId") val seriesId: Int?,
    @SerializedName("episodeId") val episodeId: Int?,
    @SerializedName("trackedDownloadStatus") val trackedDownloadStatus: String?,
    @SerializedName("trackedDownloadState") val trackedDownloadState: String? = null,
    @SerializedName("statusMessages") val statusMessages: List<com.example.mediamanager.data.remote.dto.ArrQueueStatusMessageDto>? = null,
    @SerializedName("errorMessage") val errorMessage: String? = null
)

// Episode DTOs
data class EpisodeDto(
    @SerializedName("id") val id: Int,
    @SerializedName("seriesId") val seriesId: Int,
    @SerializedName("tvdbId") val tvdbId: Int?,
    @SerializedName("episodeFileId") val episodeFileId: Int?,
    @SerializedName("seasonNumber") val seasonNumber: Int,
    @SerializedName("episodeNumber") val episodeNumber: Int,
    @SerializedName("title") val title: String?,
    @SerializedName("airDate") val airDate: String?,
    @SerializedName("airDateUtc") val airDateUtc: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("hasFile") val hasFile: Boolean?,
    @SerializedName("monitored") val monitored: Boolean?,
    @SerializedName("absoluteEpisodeNumber") val absoluteEpisodeNumber: Int?,
    @SerializedName("sceneAbsoluteEpisodeNumber") val sceneAbsoluteEpisodeNumber: Int?,
    @SerializedName("sceneEpisodeNumber") val sceneEpisodeNumber: Int?,
    @SerializedName("sceneSeasonNumber") val sceneSeasonNumber: Int?,
    @SerializedName("unverifiedSceneNumbering") val unverifiedSceneNumbering: Boolean?,
    @SerializedName("grabbed") val grabbed: Boolean?,
    @SerializedName("series") val series: SeriesDto?
)

data class EpisodeMonitorRequest(
    @SerializedName("episodeIds") val episodeIds: List<Int>,
    @SerializedName("monitored") val monitored: Boolean
)

// Manual search / release DTOs
data class QualityWrapperDto(
    @SerializedName("quality") val quality: QualityDto?
)

data class QualityDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("name") val name: String?,
    @SerializedName("resolution") val resolution: Int?
)

data class ReleaseDto(
    @SerializedName("guid") val guid: String,
    @SerializedName("quality") val quality: QualityWrapperDto?,
    @SerializedName("customFormats") val customFormats: List<CustomFormatDto>?,
    @SerializedName("customFormatScore") val customFormatScore: Int?,
    @SerializedName("age") val age: Int?,
    @SerializedName("ageHours") val ageHours: Double?,
    @SerializedName("ageMinutes") val ageMinutes: Double?,
    @SerializedName("size") val size: Long?,
    @SerializedName("indexerId") val indexerId: Int?,
    @SerializedName("indexer") val indexer: String?,
    @SerializedName("releaseGroup") val releaseGroup: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("seeders") val seeders: Int?,
    @SerializedName("leechers") val leechers: Int?,
    @SerializedName("protocol") val protocol: String?,
    @SerializedName("rejected") val rejected: Boolean?,
    @SerializedName("rejections") val rejections: List<String>?,
    @SerializedName("downloadAllowed") val downloadAllowed: Boolean?,
    @SerializedName("infoUrl") val infoUrl: String?
)

data class CustomFormatDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("name") val name: String?
)

data class GrabReleaseRequest(
    @SerializedName("guid") val guid: String,
    @SerializedName("indexerId") val indexerId: Int
)

// Command DTOs
data class CommandRequest(
    @SerializedName("name") val name: String,
    @SerializedName("seriesId") val seriesId: Int? = null,
    @SerializedName("seasonNumber") val seasonNumber: Int? = null,
    @SerializedName("episodeIds") val episodeIds: List<Int>? = null
)

data class CommandResponseDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String?,
    @SerializedName("commandName") val commandName: String?,
    @SerializedName("message") val message: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("queued") val queued: String?,
    @SerializedName("started") val started: String?,
    @SerializedName("ended") val ended: String?,
    @SerializedName("stateChangeTime") val stateChangeTime: String?
)

// Wanted/Missing DTOs
data class WantedMissingResponseDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<WantedEpisodeDto>?
)

data class WantedEpisodeDto(
    @SerializedName("id") val id: Int,
    @SerializedName("seriesId") val seriesId: Int,
    @SerializedName("seasonNumber") val seasonNumber: Int,
    @SerializedName("episodeNumber") val episodeNumber: Int,
    @SerializedName("title") val title: String?,
    @SerializedName("airDate") val airDate: String?,
    @SerializedName("airDateUtc") val airDateUtc: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("hasFile") val hasFile: Boolean?,
    @SerializedName("monitored") val monitored: Boolean?,
    @SerializedName("series") val series: SeriesDto?
)

// Log DTOs
data class LogResponseDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<LogRecordDto>?
)

data class LogRecordDto(
    @SerializedName("id") val id: Int,
    @SerializedName("time") val time: String?,
    @SerializedName("level") val level: String?,
    @SerializedName("logger") val logger: String?,
    @SerializedName("message") val message: String?,
    @SerializedName("exception") val exception: String?,
    @SerializedName("exceptionType") val exceptionType: String?
)

// Backup DTOs
data class BackupDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String?,
    @SerializedName("path") val path: String?,
    @SerializedName("type") val type: String?,
    @SerializedName("time") val time: String?
)

data class RestoreBackupRequest(
    @SerializedName("id") val id: Int
)
