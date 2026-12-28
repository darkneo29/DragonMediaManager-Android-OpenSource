package com.example.mediamanager.domain.model

/**
 * Domain model for a TMDB movie (simplified for UI).
 */
data class TmdbMovie(
    val id: Int,
    val title: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String?,
    val year: Int?,
    val voteAverage: Double?,
    val isInLibrary: Boolean = false,  // Will be checked against Radarr
    val libraryId: Int? = null  // Radarr movie ID if in library
)

/**
 * Domain model for a TMDB TV show (simplified for UI).
 */
data class TmdbTVShow(
    val id: Int,
    val name: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val firstAirDate: String?,
    val year: Int?,
    val voteAverage: Double?,
    val isInLibrary: Boolean = false,  // Will be checked against Sonarr
    val tvdbId: Int? = null,  // TVDB ID for Sonarr matching
    val libraryId: Int? = null  // Sonarr series ID if in library
)

/**
 * Domain model for detailed TMDB movie info.
 */
data class TmdbMovieDetails(
    val id: Int,
    val title: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String?,
    val year: Int?,
    val runtime: Int?,
    val voteAverage: Double?,
    val genres: List<String>,
    val status: String?,
    val tagline: String?
)

/**
 * Domain model for detailed TMDB TV show info.
 */
data class TmdbTVShowDetails(
    val id: Int,
    val name: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val firstAirDate: String?,
    val year: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val voteAverage: Double?,
    val genres: List<String>,
    val networks: List<String>,
    val status: String?,
    val tagline: String?,
    val tvdbId: Int?
)
