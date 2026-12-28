package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.bazarr.BazarrBadgesDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrEpisodesResponseDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrMoviesResponseDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrSystemStatusResponseDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrWantedEpisodesResponseDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrWantedMoviesResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.Query

interface BazarrApiService {

    @GET("api/system/status")
    suspend fun getSystemStatus(
        @Header("X-API-KEY") apiKey: String
    ): Response<BazarrSystemStatusResponseDto>

    @GET("api/movies/wanted")
    suspend fun getWantedMovies(
        @Header("X-API-KEY") apiKey: String,
        @Query("start") start: Int = 0,
        @Query("length") length: Int = -1
    ): Response<BazarrWantedMoviesResponseDto>

    @GET("api/episodes/wanted")
    suspend fun getWantedEpisodes(
        @Header("X-API-KEY") apiKey: String,
        @Query("start") start: Int = 0,
        @Query("length") length: Int = -1
    ): Response<BazarrWantedEpisodesResponseDto>

    @GET("api/movies")
    suspend fun getMovieSubtitleState(
        @Header("X-API-KEY") apiKey: String,
        @Query("radarrid[]") radarrId: List<Int>
    ): Response<BazarrMoviesResponseDto>

    @GET("api/episodes")
    suspend fun getSeriesEpisodeSubtitleStates(
        @Header("X-API-KEY") apiKey: String,
        @Query("seriesid[]") seriesId: List<Int>
    ): Response<BazarrEpisodesResponseDto>

    @PATCH("api/movies")
    suspend fun searchMissingMovieSubtitles(
        @Header("X-API-KEY") apiKey: String,
        @Query("radarrid") radarrId: Int,
        @Query("action") action: String = "search-missing"
    ): Response<Unit>

    @PATCH("api/series")
    suspend fun searchMissingSeriesSubtitles(
        @Header("X-API-KEY") apiKey: String,
        @Query("seriesid") seriesId: Int,
        @Query("action") action: String = "search-missing"
    ): Response<Unit>

    @PATCH("api/movies/subtitles")
    suspend fun downloadMovieSubtitle(
        @Header("X-API-KEY") apiKey: String,
        @Query("radarrid") radarrId: Int,
        @Query("language") language: String,
        @Query("forced") forced: String,
        @Query("hi") hi: String
    ): Response<Unit>

    @PATCH("api/episodes/subtitles")
    suspend fun downloadEpisodeSubtitle(
        @Header("X-API-KEY") apiKey: String,
        @Query("seriesid") seriesId: Int,
        @Query("episodeid") episodeId: Int,
        @Query("language") language: String,
        @Query("forced") forced: String,
        @Query("hi") hi: String
    ): Response<Unit>

    @GET("api/badges")
    suspend fun getWantedCounts(
        @Header("X-API-KEY") apiKey: String
    ): Response<BazarrBadgesDto>
}
