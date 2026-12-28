package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.TmdbExternalIdsDto
import com.example.mediamanager.data.remote.dto.TmdbFindResponse
import com.example.mediamanager.data.remote.dto.TmdbMovieDetailsDto
import com.example.mediamanager.data.remote.dto.TmdbMovieDto
import com.example.mediamanager.data.remote.dto.TmdbPagedResponse
import com.example.mediamanager.data.remote.dto.TmdbTVShowDetailsDto
import com.example.mediamanager.data.remote.dto.TmdbTVShowDto
import com.example.mediamanager.data.remote.dto.TmdbVideosResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * TMDB API service for fetching trending and upcoming movies/TV shows.
 * Base URL: https://api.themoviedb.org/3/
 * Authentication: Bearer token in Authorization header
 */
interface TmdbApiService {

    // Trending endpoints
    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("trending/tv/week")
    suspend fun getTrendingTVShows(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    // Upcoming/Now Playing
    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US",
        @Query("region") region: String = "US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("tv/on_the_air")
    suspend fun getOnTheAirTVShows(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    // Discover lists (popular / top rated / airing today)
    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("tv/popular")
    suspend fun getPopularTVShows(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedTVShows(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    @GET("tv/airing_today")
    suspend fun getAiringTodayTVShows(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    // Details
    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): TmdbMovieDetailsDto

    @GET("tv/{tv_id}")
    suspend fun getTVShowDetails(
        @Path("tv_id") tvId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "external_ids"
    ): TmdbTVShowDetailsDto

    // External IDs
    @GET("tv/{tv_id}/external_ids")
    suspend fun getTVShowExternalIds(
        @Path("tv_id") tvId: Int
    ): TmdbExternalIdsDto

    // Videos/Trailers
    // Note: Not filtering by language to get all available trailers
    @GET("movie/{movie_id}/videos")
    suspend fun getMovieVideos(
        @Path("movie_id") movieId: Int
    ): TmdbVideosResponse

    @GET("tv/{tv_id}/videos")
    suspend fun getTVShowVideos(
        @Path("tv_id") tvId: Int
    ): TmdbVideosResponse

    // Find by External ID
    @GET("find/{external_id}")
    suspend fun findByExternalId(
        @Path("external_id") externalId: String,
        @Query("external_source") externalSource: String
    ): TmdbFindResponse

    // Search
    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("search/tv")
    suspend fun searchTVShows(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbTVShowDto>

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
        const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p/"
        const val POSTER_SIZE_W185 = "w185"
        const val POSTER_SIZE_W342 = "w342"
        const val POSTER_SIZE_W500 = "w500"
        const val BACKDROP_SIZE_W780 = "w780"
        const val BACKDROP_SIZE_W1280 = "w1280"

        fun getPosterUrl(path: String?, size: String = POSTER_SIZE_W342): String? {
            return path?.let { "$IMAGE_BASE_URL$size$it" }
        }

        fun getBackdropUrl(path: String?, size: String = BACKDROP_SIZE_W780): String? {
            return path?.let { "$IMAGE_BASE_URL$size$it" }
        }
    }
}
