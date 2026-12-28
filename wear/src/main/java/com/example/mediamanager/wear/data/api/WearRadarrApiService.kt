package com.example.mediamanager.wear.data.api

import com.example.mediamanager.wear.data.dto.MovieLookupDto
import com.example.mediamanager.wear.data.dto.WearAddMovieRequest
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface WearRadarrApiService {

    @GET("api/v3/movie/lookup")
    suspend fun lookupMovie(
        @Query("term") term: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<MovieLookupDto>>

    @POST("api/v3/movie")
    suspend fun addMovie(
        @Body movie: WearAddMovieRequest,
        @Header("X-Api-Key") apiKey: String
    ): Response<MovieLookupDto>

    @GET("api/v3/qualityprofile")
    suspend fun getQualityProfiles(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<WearQualityProfileDto>>

    @GET("api/v3/rootfolder")
    suspend fun getRootFolders(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<WearRootFolderDto>>

    @GET("api/v3/movie")
    suspend fun getMovies(
        @Header("X-Api-Key") apiKey: String
    ): Response<List<com.example.mediamanager.wear.data.dto.WearLibraryItemDto>>

    @GET("api/v3/calendar")
    suspend fun getCalendar(
        @Query("start") start: String,
        @Query("end") end: String,
        @Header("X-Api-Key") apiKey: String
    ): Response<List<com.example.mediamanager.wear.data.dto.WearRadarrCalendarDto>>
}
