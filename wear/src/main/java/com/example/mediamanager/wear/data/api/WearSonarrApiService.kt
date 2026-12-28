package com.example.mediamanager.wear.data.api

import com.example.mediamanager.wear.data.dto.SeriesLookupDto
import com.example.mediamanager.wear.data.dto.WearAddSeriesRequest
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface WearSonarrApiService {

    @GET("api/v3/series/lookup")
    suspend fun lookupSeries(
        @Query("term") term: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<SeriesLookupDto>>

    @POST("api/v3/series")
    suspend fun addSeries(
        @Body series: WearAddSeriesRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<SeriesLookupDto>

    @GET("api/v3/qualityprofile")
    suspend fun getQualityProfiles(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<WearQualityProfileDto>>

    @GET("api/v3/rootfolder")
    suspend fun getRootFolders(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<WearRootFolderDto>>

    @GET("api/v3/series")
    suspend fun getSeries(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<com.example.mediamanager.wear.data.dto.WearLibraryItemDto>>

    @GET("api/v3/calendar")
    suspend fun getCalendar(
        @Query("start") start: String,
        @Query("end") end: String,
        @Header("X-Api-Key") apiKey: String,
        @Query("includeSeries") includeSeries: Boolean = true
    ): Response<List<com.example.mediamanager.wear.data.dto.WearSonarrCalendarDto>>
}
