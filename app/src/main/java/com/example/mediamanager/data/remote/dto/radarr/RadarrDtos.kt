package com.example.mediamanager.data.remote.dto.radarr

import com.google.gson.annotations.SerializedName

data class SystemStatusDto(
    @SerializedName("version") val version: String,
    @SerializedName("appName") val appName: String?
)

data class MovieDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("originalTitle") val originalTitle: String?,
    @SerializedName("sortTitle") val sortTitle: String?,
    @SerializedName("sizeOnDisk") val sizeOnDisk: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("inCinemas") val inCinemas: String?,
    @SerializedName("physicalRelease") val physicalRelease: String?,
    @SerializedName("digitalRelease") val digitalRelease: String?,
    @SerializedName("images") val images: List<MovieImageDto>?,
    @SerializedName("website") val website: String?,
    @SerializedName("year") val year: Int?,
    @SerializedName("hasFile") val hasFile: Boolean?,
    @SerializedName("youTubeTrailerId") val youTubeTrailerId: String?,
    @SerializedName("studio") val studio: String?,
    @SerializedName("path") val path: String?,
    @SerializedName("qualityProfileId") val qualityProfileId: Int?,
    @SerializedName("monitored") val monitored: Boolean?,
    @SerializedName("minimumAvailability") val minimumAvailability: String?,
    @SerializedName("isAvailable") val isAvailable: Boolean?,
    @SerializedName("folderName") val folderName: String?,
    @SerializedName("runtime") val runtime: Int?,
    @SerializedName("cleanTitle") val cleanTitle: String?,
    @SerializedName("imdbId") val imdbId: String?,
    @SerializedName("tmdbId") val tmdbId: Int?,
    @SerializedName("titleSlug") val titleSlug: String?,
    @SerializedName("rootFolderPath") val rootFolderPath: String?,
    @SerializedName("genres") val genres: List<String>?,
    @SerializedName("tags") val tags: List<Int>?,
    @SerializedName("added") val added: String?,
    @SerializedName("movieFile") val movieFile: MovieFileDto?
)

data class MovieImageDto(
    @SerializedName("coverType") val coverType: String?,
    @SerializedName("url") val url: String?,
    @SerializedName("remoteUrl") val remoteUrl: String?
)

data class MovieFileDto(
    @SerializedName("id") val id: Int,
    @SerializedName("relativePath") val relativePath: String?,
    @SerializedName("path") val path: String?,
    @SerializedName("size") val size: Long?,
    @SerializedName("dateAdded") val dateAdded: String?,
    @SerializedName("quality") val quality: MovieFileQualityDto?,
    @SerializedName("mediaInfo") val mediaInfo: MovieFileMediaInfoDto?,
    @SerializedName("releaseGroup") val releaseGroup: String?,
    @SerializedName("sceneName") val sceneName: String?
)

data class MovieFileQualityDto(
    @SerializedName("quality") val quality: MovieFileQualityDetailDto?
)

data class MovieFileQualityDetailDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("name") val name: String?,
    @SerializedName("resolution") val resolution: Int?
)

data class MovieFileMediaInfoDto(
    @SerializedName("videoBitDepth") val videoBitDepth: Int?,
    @SerializedName("videoCodec") val videoCodec: String?,
    @SerializedName("videoBitrate") val videoBitrate: Long?,
    @SerializedName("videoFps") val videoFps: Double?,
    @SerializedName("resolution") val resolution: String?,
    @SerializedName("runTime") val runTime: String?,
    @SerializedName("audioChannels") val audioChannels: Double?,
    @SerializedName("audioCodec") val audioCodec: String?,
    @SerializedName("audioLanguages") val audioLanguages: String?,
    @SerializedName("subtitles") val subtitles: String?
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

data class AddMovieRequest(
    @SerializedName("title") val title: String,
    @SerializedName("tmdbId") val tmdbId: Int,
    @SerializedName("qualityProfileId") val qualityProfileId: Int,
    @SerializedName("rootFolderPath") val rootFolderPath: String,
    @SerializedName("monitored") val monitored: Boolean = true,
    @SerializedName("minimumAvailability") val minimumAvailability: String = "released",
    @SerializedName("tags") val tags: List<Int> = emptyList(),
    @SerializedName("addOptions") val addOptions: AddMovieOptions = AddMovieOptions()
)

data class AddMovieOptions(
    @SerializedName("monitor") val monitor: String = "movieOnly",
    @SerializedName("searchForMovie") val searchForMovie: Boolean = true,
    @SerializedName("addMethod") val addMethod: String = "manual"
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
    @SerializedName("movieId") val movieId: Int?,
    @SerializedName("trackedDownloadStatus") val trackedDownloadStatus: String?,
    @SerializedName("trackedDownloadState") val trackedDownloadState: String? = null,
    @SerializedName("statusMessages") val statusMessages: List<com.example.mediamanager.data.remote.dto.ArrQueueStatusMessageDto>? = null,
    @SerializedName("errorMessage") val errorMessage: String? = null
)

// Command DTOs for Radarr management actions
data class CommandRequest(
    @SerializedName("name") val name: String,
    @SerializedName("movieIds") val movieIds: List<Int>? = null,
    @SerializedName("movieId") val movieId: Int? = null
)

data class CommandResponseDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String?,
    @SerializedName("commandName") val commandName: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("queued") val queued: String?,
    @SerializedName("started") val started: String?,
    @SerializedName("ended") val ended: String?,
    @SerializedName("stateChangeTime") val stateChangeTime: String?
)

// Extended MovieFile DTO with quality info
data class MovieFileDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("relativePath") val relativePath: String?,
    @SerializedName("path") val path: String?,
    @SerializedName("size") val size: Long?,
    @SerializedName("dateAdded") val dateAdded: String?,
    @SerializedName("quality") val quality: QualityWrapperDto?,
    @SerializedName("mediaInfo") val mediaInfo: MediaInfoDto?,
    @SerializedName("sceneName") val sceneName: String?,
    @SerializedName("releaseGroup") val releaseGroup: String?
)

data class QualityWrapperDto(
    @SerializedName("quality") val quality: QualityDto?
)

data class QualityDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("name") val name: String?,
    @SerializedName("resolution") val resolution: Int?
)

data class MediaInfoDto(
    @SerializedName("videoBitDepth") val videoBitDepth: Int?,
    @SerializedName("videoCodec") val videoCodec: String?,
    @SerializedName("videoBitrate") val videoBitrate: Long?,
    @SerializedName("videoFps") val videoFps: Double?,
    @SerializedName("resolution") val resolution: String?,
    @SerializedName("runTime") val runTime: String?,
    @SerializedName("audioChannels") val audioChannels: Double?,
    @SerializedName("audioCodec") val audioCodec: String?,
    @SerializedName("audioLanguages") val audioLanguages: String?,
    @SerializedName("subtitles") val subtitles: String?
)

// Manual search / release DTOs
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

// History DTOs
data class HistoryResponseDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<HistoryRecordDto>?
)

data class HistoryRecordDto(
    @SerializedName("id") val id: Int,
    @SerializedName("movieId") val movieId: Int?,
    @SerializedName("sourceTitle") val sourceTitle: String?,
    @SerializedName("quality") val quality: QualityWrapperDto?,
    @SerializedName("eventType") val eventType: String?,
    @SerializedName("date") val date: String?,
    @SerializedName("data") val data: HistoryDataDto?
)

data class HistoryDataDto(
    @SerializedName("indexer") val indexer: String?,
    @SerializedName("releaseGroup") val releaseGroup: String?,
    @SerializedName("droppedPath") val droppedPath: String?,
    @SerializedName("importedPath") val importedPath: String?,
    @SerializedName("reason") val reason: String?
)

// Wanted/Missing DTOs
data class WantedMissingResponseDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<MovieDto>?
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
