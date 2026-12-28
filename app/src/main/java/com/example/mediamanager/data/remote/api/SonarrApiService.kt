package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.sonarr.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface SonarrApiService {

    @GET("api/v3/manualimport")
    suspend fun getManualImports(
        @Query("folder") folder: String,
        @Query("filterExistingFiles") filterExistingFiles: Boolean = true,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @POST("api/v3/manualimport")
    suspend fun importManually(
        @Body items: List<JsonObject>,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @GET("api/v3/indexer")
    suspend fun getIndexers(@Header("X-Api-Key") apiKey: String): Response<List<JsonObject>>

    @PUT("api/v3/indexer/{id}")
    suspend fun updateIndexer(
        @Path("id") id: Int,
        @Body indexer: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<JsonObject>

    @POST("api/v3/indexer/testall")
    suspend fun testAllIndexers(@Header("X-Api-Key") apiKey: String): Response<Unit>

    @GET("api/v3/downloadclient")
    suspend fun getDownloadClients(@Header("X-Api-Key") apiKey: String): Response<List<JsonObject>>

    @PUT("api/v3/downloadclient/{id}")
    suspend fun updateDownloadClient(
        @Path("id") id: Int,
        @Body client: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<JsonObject>

    @POST("api/v3/downloadclient/testall")
    suspend fun testAllDownloadClients(@Header("X-Api-Key") apiKey: String): Response<Unit>

    @GET("api/v3/system/status")
    suspend fun getSystemStatus(
        @Header("X-Api-Key") apiKey: String
    ): Response<SystemStatusDto>

    @GET("api/v3/health")
    suspend fun getHealth(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @GET("api/v3/update")
    suspend fun getUpdates(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @GET("api/v3/series")
    suspend fun getSeries(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<SeriesDto>>

    @GET("api/v3/calendar")
    suspend fun getCalendar(
        @Query("start") start: String,
        @Query("end") end: String,
        @Query("includeSeries") includeSeries: Boolean = true,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<EpisodeDto>>

    @GET("api/v3/series/{id}")
    suspend fun getSeriesById(
        @Path("id") id: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<SeriesDto>

    @GET("api/v3/series/lookup")
    suspend fun lookupSeries(
        @Query("term") term: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<SeriesDto>>

    @POST("api/v3/series")
    suspend fun addSeries(
        @Body series: AddSeriesRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<SeriesDto>

    @PUT("api/v3/series/{id}")
    suspend fun updateSeries(
        @Path("id") id: Int,
        @Body series: SeriesDto,
        @Header("X-Api-Key") apiKey: String,
        @Query("moveFiles") moveFiles: Boolean = false
    ): Response<SeriesDto>

    @DELETE("api/v3/series/{id}")
    suspend fun deleteSeries(
        @Path("id") id: Int,
        @Query("deleteFiles") deleteFiles: Boolean = false,
        @Query("addImportListExclusion") addImportExclusion: Boolean = false,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @GET("api/v3/queue")
    suspend fun getQueue(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): Response<QueueResponseDto>

    @DELETE("api/v3/queue/{id}")
    suspend fun removeQueueItem(
        @Path("id") id: Int,
        @Query("removeFromClient") removeFromClient: Boolean = true,
        @Query("blocklist") blocklist: Boolean = false,
        @Query("skipRedownload") skipRedownload: Boolean = false,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @GET("api/v3/qualityprofile")
    suspend fun getQualityProfiles(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<QualityProfileDto>>

    @GET("api/v3/rootfolder")
    suspend fun getRootFolders(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<RootFolderDto>>

    @GET("api/v3/tag")
    suspend fun getTags(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<TagDto>>

    // Episode endpoints
    @GET("api/v3/episode")
    suspend fun getEpisodes(
        @Query("seriesId") seriesId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<EpisodeDto>>

    @GET("api/v3/episode")
    suspend fun getEpisodesBySeason(
        @Query("seriesId") seriesId: Int,
        @Query("seasonNumber") seasonNumber: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<EpisodeDto>>

    @PUT("api/v3/episode/monitor")
    suspend fun updateEpisodeMonitoredBulk(
        @Body request: EpisodeMonitorRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<EpisodeDto>>

    // Episode file endpoints
    @DELETE("api/v3/episodefile/{id}")
    suspend fun deleteEpisodeFile(
        @Path("id") fileId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Library file management (episode files, history matching, bulk editor)
    @GET("api/v3/episodefile")
    suspend fun getEpisodeFiles(
        @Query("seriesId") seriesId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @GET("api/v3/episodefile/{id}")
    suspend fun getEpisodeFileById(
        @Path("id") fileId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<JsonObject>

    @GET("api/v3/history/series")
    suspend fun getSeriesHistoryRecords(
        @Query("seriesId") seriesId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @POST("api/v3/history/failed/{id}")
    suspend fun markHistoryFailed(
        @Path("id") historyId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @PUT("api/v3/series/editor")
    suspend fun editSeriesBulk(
        @Body body: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @HTTP(method = "DELETE", path = "api/v3/series/editor", hasBody = true)
    suspend fun deleteSeriesBulk(
        @Body body: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Manual search / releases
    @GET("api/v3/release")
    suspend fun getReleasesForEpisode(
        @Query("episodeId") episodeId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<ReleaseDto>>

    @POST("api/v3/release")
    suspend fun grabRelease(
        @Body request: GrabReleaseRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Command endpoints
    @POST("api/v3/command")
    suspend fun executeCommand(
        @Body command: CommandRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<CommandResponseDto>

    // Wanted/Missing endpoints
    @GET("api/v3/wanted/missing")
    suspend fun getWantedMissing(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("sortKey") sortKey: String = "airDateUtc",
        @Query("sortDirection") sortDirection: String = "descending",
        @Query("includeSeries") includeSeries: Boolean = true
    ): Response<WantedMissingResponseDto>

    @GET("api/v3/wanted/cutoff")
    suspend fun getWantedCutoff(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("sortKey") sortKey: String = "airDateUtc",
        @Query("sortDirection") sortDirection: String = "descending",
        @Query("includeSeries") includeSeries: Boolean = true
    ): Response<WantedMissingResponseDto>

    // Log endpoints
    @GET("api/v3/log")
    suspend fun getLogs(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Query("sortKey") sortKey: String = "time",
        @Query("sortDirection") sortDirection: String = "descending"
    ): Response<LogResponseDto>

    // Backup endpoints
    @GET("api/v3/system/backup")
    suspend fun getBackups(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<BackupDto>>

    @POST("api/v3/system/backup/restore/{id}")
    suspend fun restoreBackup(
        @Path("id") id: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Downloads activity (history, blocklist)
    @GET("api/v3/history")
    suspend fun getActivityHistory(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("sortKey") sortKey: String = "date",
        @Query("sortDirection") sortDirection: String = "descending"
    ): Response<com.example.mediamanager.data.remote.dto.ArrActivityPageDto>

    @GET("api/v3/blocklist")
    suspend fun getBlocklist(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 100,
        @Query("sortKey") sortKey: String = "date",
        @Query("sortDirection") sortDirection: String = "descending"
    ): Response<com.example.mediamanager.data.remote.dto.ArrActivityPageDto>

    @DELETE("api/v3/blocklist/{id}")
    suspend fun deleteBlocklistItem(
        @Path("id") id: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>
}
