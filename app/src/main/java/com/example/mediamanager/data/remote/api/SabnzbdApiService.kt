package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.sabnzbd.*
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface SabnzbdApiService {

    @GET("api")
    suspend fun getVersion(
        @Query("mode") mode: String = "version",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<VersionResponseDto>

    @GET("api")
    suspend fun getQueue(
        @Query("mode") mode: String = "queue",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<QueueResponseDto>

    @GET("api")
    suspend fun getHistory(
        @Query("mode") mode: String = "history",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String,
        @Query("limit") limit: Int = 50
    ): Response<HistoryResponseDto>

    @GET("api")
    suspend fun pauseQueue(
        @Query("mode") mode: String = "pause",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun resumeQueue(
        @Query("mode") mode: String = "resume",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun pauseDownload(
        @Query("mode") mode: String = "queue",
        @Query("name") name: String = "pause",
        @Query("value") nzoId: String,
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun resumeDownload(
        @Query("mode") mode: String = "queue",
        @Query("name") name: String = "resume",
        @Query("value") nzoId: String,
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun deleteDownload(
        @Query("mode") mode: String = "queue",
        @Query("name") name: String = "delete",
        @Query("value") nzoId: String,
        @Query("del_files") deleteFiles: Int = 1,
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    // Downloads screen additions

    /** Sets the speed limit as a percentage of SABnzbd's configured maximum line speed. */
    @GET("api")
    suspend fun setSpeedLimit(
        @Query("mode") mode: String = "config",
        @Query("name") name: String = "speedlimit",
        @Query("value") percent: Int,
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun deleteHistoryItem(
        @Query("mode") mode: String = "history",
        @Query("name") name: String = "delete",
        @Query("value") nzoId: String,
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun clearHistory(
        @Query("mode") mode: String = "history",
        @Query("name") name: String = "delete",
        @Query("value") value: String = "all",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>

    @GET("api")
    suspend fun getWarnings(
        @Query("mode") mode: String = "warnings",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<WarningsResponseDto>

    @GET("api")
    suspend fun clearWarnings(
        @Query("mode") mode: String = "warnings",
        @Query("name") name: String = "clear",
        @Query("output") output: String = "json",
        @Query("apikey") apiKey: String
    ): Response<ApiResultDto>
}
