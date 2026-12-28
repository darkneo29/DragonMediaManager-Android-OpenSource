package com.example.mediamanager.wear.data.api

import com.example.mediamanager.wear.data.dto.WearSabActionDto
import com.example.mediamanager.wear.data.dto.WearSabQueueResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/** Minimal SABnzbd API surface used by the watch: queue status plus queue pause/resume. */
interface WearSabnzbdApiService {

    @GET("api")
    suspend fun getQueue(
        @Query("apikey") apiKey: String,
        @Query("mode") mode: String = "queue",
        @Query("output") output: String = "json",
        @Query("limit") limit: Int = 10
    ): Response<WearSabQueueResponseDto>

    @GET("api")
    suspend fun pauseQueue(
        @Query("apikey") apiKey: String,
        @Query("mode") mode: String = "pause",
        @Query("output") output: String = "json"
    ): Response<WearSabActionDto>

    @GET("api")
    suspend fun resumeQueue(
        @Query("apikey") apiKey: String,
        @Query("mode") mode: String = "resume",
        @Query("output") output: String = "json"
    ): Response<WearSabActionDto>
}
