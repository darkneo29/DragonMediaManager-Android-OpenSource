package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.CommandResult
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.ArrHealthWarning
import com.example.mediamanager.domain.model.ArrUpdateStatus
import com.example.mediamanager.util.Resource

interface SonarrRepository {
    suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean>
    suspend fun getSeries(forceRefresh: Boolean = false): Resource<List<Series>>
    suspend fun getCalendarEpisodes(start: String, end: String): Resource<List<SonarrCalendarEpisode>>
    suspend fun getSeriesById(id: Int, forceRefresh: Boolean = false): Resource<Series>
    suspend fun searchSeries(term: String): Resource<List<Series>>
    suspend fun addSeries(
        title: String,
        tvdbId: Int,
        qualityProfileId: Int,
        rootFolderPath: String,
        monitorMode: String,
        searchForMissingEpisodes: Boolean,
        searchForCutoffUnmetEpisodes: Boolean,
        seriesType: String = "standard",
        seasonFolder: Boolean = true,
        monitorNewItems: String = "all",
        tags: List<Int> = emptyList(),
        /** Series-level monitored flag; null derives it from [monitorMode] ("none" = unmonitored). */
        monitored: Boolean? = null
    ): Resource<Series>
    suspend fun updateSeries(series: Series, moveFiles: Boolean = false): Resource<Series>
    suspend fun deleteSeries(id: Int, deleteFiles: Boolean, addImportExclusion: Boolean = false): Resource<Unit>
    suspend fun getQualityProfiles(forceRefresh: Boolean = false): Resource<List<QualityProfile>>
    suspend fun getRootFolders(forceRefresh: Boolean = false): Resource<List<RootFolder>>
    suspend fun getQueueItems(): Resource<List<ArrQueueItem>>
    suspend fun removeQueueItem(id: Int, blocklist: Boolean): Resource<Unit>
    suspend fun getTags(forceRefresh: Boolean = false): Resource<List<MediaTag>>
    suspend fun getManualImports(folder: String): Resource<List<ManualImportItem>>
    suspend fun importManually(paths: List<String>): Resource<Unit>
    suspend fun getIndexers(): Resource<List<ArrServiceConfig>>
    suspend fun updateIndexer(id: Int, enabled: Boolean, priority: Int): Resource<Unit>
    suspend fun testAllIndexers(): Resource<Unit>
    suspend fun getDownloadClients(): Resource<List<ArrServiceConfig>>
    suspend fun updateDownloadClient(id: Int, enabled: Boolean, priority: Int): Resource<Unit>
    suspend fun testAllDownloadClients(): Resource<Unit>
    suspend fun getHealthWarnings(): Resource<List<ArrHealthWarning>>
    suspend fun getUpdateStatus(): Resource<ArrUpdateStatus>

    // Episode management
    suspend fun getEpisodesBySeason(seriesId: Int, seasonNumber: Int): Resource<List<Episode>>
    suspend fun updateEpisodeMonitored(episodeId: Int, monitored: Boolean): Resource<Episode>
    suspend fun updateSeasonMonitored(seriesId: Int, seasonNumber: Int, monitored: Boolean): Resource<List<Episode>>

    // Episode file management
    suspend fun deleteEpisodeFile(episodeFileId: Int): Resource<Unit>

    // Library file management & bulk editing
    suspend fun getAllEpisodes(seriesId: Int): Resource<List<Episode>>
    suspend fun getEpisodeFiles(seriesId: Int): Resource<List<com.example.mediamanager.domain.model.EpisodeFile>>
    suspend fun getEpisodeFileIdentity(fileId: Int): Resource<com.example.mediamanager.domain.model.MediaFileIdentity>
    suspend fun getSeriesDownloadHistory(seriesId: Int): Resource<List<com.example.mediamanager.domain.model.MediaDownloadHistory>>
    suspend fun markHistoryFailed(historyId: Int): Resource<Unit>
    suspend fun editSeries(ids: List<Int>, monitored: Boolean? = null, qualityProfileId: Int? = null): Resource<Unit>
    suspend fun deleteSeriesBulk(ids: List<Int>, deleteFiles: Boolean, addImportExclusion: Boolean = false): Resource<Unit>

    // Manual search / releases
    suspend fun getReleasesForEpisode(episodeId: Int): Resource<List<MovieRelease>>
    suspend fun grabRelease(guid: String, indexerId: Int): Resource<Unit>

    // Commands
    suspend fun searchSeriesCommand(seriesId: Int): Resource<CommandResult>
    suspend fun searchSeasonCommand(seriesId: Int, seasonNumber: Int): Resource<CommandResult>
    suspend fun searchEpisodeCommand(episodeIds: List<Int>): Resource<CommandResult>
    suspend fun refreshSeriesCommand(seriesId: Int): Resource<CommandResult>
    suspend fun renameSeriesCommand(seriesId: Int): Resource<CommandResult>

    // Quality profile update
    suspend fun updateSeriesQualityProfile(seriesId: Int, qualityProfileId: Int): Resource<Series>

    // Wanted/Missing
    suspend fun getWantedMissing(): Resource<List<WantedItem.Episode>>
    suspend fun getWantedCutoff(): Resource<List<WantedItem.Episode>>

    // Troubleshooting
    suspend fun getLogs(limit: Int = 10): Resource<List<LogRecord>>
    suspend fun getBackups(): Resource<List<ServiceBackup>>
    suspend fun restoreBackup(id: Int): Resource<Unit>

    // Downloads activity
    /** Most recent `api/v3/history` records (first page, newest first). */
    suspend fun getActivityHistory(pageSize: Int = 50): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>>
    /** All `api/v3/blocklist` records (paged up to [com.example.mediamanager.data.remote.ArrPagination] cap). */
    suspend fun getBlocklist(): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>>
    suspend fun deleteBlocklistItem(id: Int): Resource<Unit>
}
