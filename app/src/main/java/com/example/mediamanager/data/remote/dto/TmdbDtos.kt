package com.example.mediamanager.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * TMDB API response wrapper for paginated results.
 */
data class TmdbPagedResponse<T>(
    @SerializedName("page") val page: Int,
    @SerializedName("results") val results: List<T>,
    @SerializedName("total_pages") val totalPages: Int,
    @SerializedName("total_results") val totalResults: Int
)

/**
 * TMDB Movie DTO for trending/search results.
 */
data class TmdbMovieDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("original_title") val originalTitle: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    @SerializedName("release_date") val releaseDate: String?,
    @SerializedName("vote_average") val voteAverage: Double?,
    @SerializedName("vote_count") val voteCount: Int?,
    @SerializedName("popularity") val popularity: Double?,
    @SerializedName("genre_ids") val genreIds: List<Int>?,
    @SerializedName("adult") val adult: Boolean?,
    @SerializedName("original_language") val originalLanguage: String?,
    @SerializedName("video") val video: Boolean?
)

/**
 * TMDB TV Show DTO for trending/search results.
 */
data class TmdbTVShowDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("original_name") val originalName: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    @SerializedName("first_air_date") val firstAirDate: String?,
    @SerializedName("vote_average") val voteAverage: Double?,
    @SerializedName("vote_count") val voteCount: Int?,
    @SerializedName("popularity") val popularity: Double?,
    @SerializedName("genre_ids") val genreIds: List<Int>?,
    @SerializedName("origin_country") val originCountry: List<String>?,
    @SerializedName("original_language") val originalLanguage: String?
)

/**
 * TMDB Movie Details DTO (full movie info).
 */
data class TmdbMovieDetailsDto(
    @SerializedName("id") val id: Int,
    @SerializedName("imdb_id") val imdbId: String?,
    @SerializedName("title") val title: String,
    @SerializedName("original_title") val originalTitle: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    @SerializedName("release_date") val releaseDate: String?,
    @SerializedName("runtime") val runtime: Int?,
    @SerializedName("vote_average") val voteAverage: Double?,
    @SerializedName("vote_count") val voteCount: Int?,
    @SerializedName("budget") val budget: Long?,
    @SerializedName("revenue") val revenue: Long?,
    @SerializedName("genres") val genres: List<TmdbGenreDto>?,
    @SerializedName("production_companies") val productionCompanies: List<TmdbProductionCompanyDto>?,
    @SerializedName("status") val status: String?,
    @SerializedName("tagline") val tagline: String?
)

/**
 * TMDB TV Show Details DTO (full show info).
 */
data class TmdbTVShowDetailsDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("original_name") val originalName: String?,
    @SerializedName("overview") val overview: String?,
    @SerializedName("poster_path") val posterPath: String?,
    @SerializedName("backdrop_path") val backdropPath: String?,
    @SerializedName("first_air_date") val firstAirDate: String?,
    @SerializedName("last_air_date") val lastAirDate: String?,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int?,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int?,
    @SerializedName("vote_average") val voteAverage: Double?,
    @SerializedName("vote_count") val voteCount: Int?,
    @SerializedName("genres") val genres: List<TmdbGenreDto>?,
    @SerializedName("networks") val networks: List<TmdbNetworkDto>?,
    @SerializedName("status") val status: String?,
    @SerializedName("tagline") val tagline: String?,
    @SerializedName("type") val type: String?,
    @SerializedName("external_ids") val externalIds: TmdbExternalIdsDto?
)

data class TmdbGenreDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class TmdbProductionCompanyDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("logo_path") val logoPath: String?,
    @SerializedName("origin_country") val originCountry: String?
)

data class TmdbNetworkDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("logo_path") val logoPath: String?,
    @SerializedName("origin_country") val originCountry: String?
)

data class TmdbExternalIdsDto(
    @SerializedName("imdb_id") val imdbId: String?,
    @SerializedName("tvdb_id") val tvdbId: Int?,
    @SerializedName("facebook_id") val facebookId: String?,
    @SerializedName("instagram_id") val instagramId: String?,
    @SerializedName("twitter_id") val twitterId: String?
)

/**
 * TMDB Video DTO for trailer/clip data.
 */
data class TmdbVideoDto(
    @SerializedName("id") val id: String,
    @SerializedName("key") val key: String,
    @SerializedName("name") val name: String,
    @SerializedName("site") val site: String,
    @SerializedName("type") val type: String,
    @SerializedName("official") val official: Boolean?,
    @SerializedName("published_at") val publishedAt: String?
)

/**
 * TMDB Videos response wrapper.
 */
data class TmdbVideosResponse(
    @SerializedName("id") val id: Int,
    @SerializedName("results") val results: List<TmdbVideoDto>
)

/**
 * TMDB Find response for looking up by external IDs (e.g., TVDB ID).
 */
data class TmdbFindResponse(
    @SerializedName("tv_results") val tvResults: List<TmdbTVShowDto> = emptyList(),
    @SerializedName("movie_results") val movieResults: List<TmdbMovieDto> = emptyList()
)
