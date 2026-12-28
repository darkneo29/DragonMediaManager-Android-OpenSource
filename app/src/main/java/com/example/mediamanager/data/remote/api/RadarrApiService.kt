package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.radarr.*
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface RadarrApiService {

    @GET("api/v3/collection")
    suspend fun getCollections(@Header("X-Api-Key") apiKey: String): Response<List<JsonObject>>

    @PUT("api/v3/collection/{id}")
    suspend fun updateCollection(
        @Path("id") id: Int,
        @Body collection: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<JsonObject>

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

    @GET("api/v3/movie")
    suspend fun getMovies(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<MovieDto>>

    @GET("api/v3/calendar")
    suspend fun getCalendar(
        @Query("start") start: String,
        @Query("end") end: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<MovieDto>>

    @GET("api/v3/movie/{id}")
    suspend fun getMovieById(
        @Path("id") id: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<MovieDto>

    @GET("api/v3/movie/lookup")
    suspend fun lookupMovie(
        @Query("term") term: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<MovieDto>>

    @POST("api/v3/movie")
    suspend fun addMovie(
        @Body movie: AddMovieRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<MovieDto>

    @PUT("api/v3/movie/{id}")
    suspend fun updateMovie(
        @Path("id") id: Int,
        @Body movie: MovieDto,
        @Header("X-Api-Key") apiKey: String,
        @Query("moveFiles") moveFiles: Boolean = false
    ): Response<MovieDto>

    @DELETE("api/v3/movie/{id}")
    suspend fun deleteMovie(
        @Path("id") id: Int,
        @Query("deleteFiles") deleteFiles: Boolean = false,
        @Query("addImportExclusion") addImportExclusion: Boolean = false,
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

    // Command endpoints for movie management
    @POST("api/v3/command")
    suspend fun executeCommand(
        @Body command: CommandRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<CommandResponseDto>

    // Movie file management
    @DELETE("api/v3/moviefile/{id}")
    suspend fun deleteMovieFile(
        @Path("id") fileId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Library file management (movie files, history matching, bulk editor)
    @GET("api/v3/moviefile")
    suspend fun getMovieFiles(
        @Query("movieId") movieId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<MovieFileDto>>

    @GET("api/v3/moviefile/{id}")
    suspend fun getMovieFileById(
        @Path("id") fileId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<JsonObject>

    @GET("api/v3/history/movie")
    suspend fun getMovieHistoryRecords(
        @Query("movieId") movieId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<JsonObject>>

    @POST("api/v3/history/failed/{id}")
    suspend fun markHistoryFailed(
        @Path("id") historyId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @PUT("api/v3/movie/editor")
    suspend fun editMovies(
        @Body body: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @HTTP(method = "DELETE", path = "api/v3/movie/editor", hasBody = true)
    suspend fun deleteMoviesBulk(
        @Body body: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    @PUT("api/v3/collection")
    suspend fun updateCollections(
        @Body body: JsonObject,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // Manual search / releases
    @GET("api/v3/release")
    suspend fun getReleasesForMovie(
        @Query("movieId") movieId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<ReleaseDto>>

    @POST("api/v3/release")
    suspend fun grabRelease(
        @Body request: GrabReleaseRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<Unit>

    // History
    @GET("api/v3/history/movie")
    suspend fun getMovieHistory(
        @Query("movieId") movieId: Int,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<HistoryRecordDto>>

    // Wanted/Missing endpoints
    @GET("api/v3/wanted/missing")
    suspend fun getWantedMissing(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("sortKey") sortKey: String = "digitalRelease",
        @Query("sortDirection") sortDirection: String = "descending"
    ): Response<WantedMissingResponseDto>

    @GET("api/v3/wanted/cutoff")
    suspend fun getWantedCutoff(
        @Header("X-Api-Key") apiKey: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("sortKey") sortKey: String = "dateAdded",
        @Query("sortDirection") sortDirection: String = "descending"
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
