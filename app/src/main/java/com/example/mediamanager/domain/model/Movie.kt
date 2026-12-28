package com.example.mediamanager.domain.model

data class Movie(
    val id: Int,
    val title: String,
    val originalTitle: String,
    val status: String,
    val overview: String,
    val year: Int,
    val posterUrl: String?,
    val fanartUrl: String?,
    val hasFile: Boolean,
    val monitored: Boolean,
    val path: String,
    val qualityProfileId: Int,
    val tmdbId: Int,
    val imdbId: String?,
    val runtime: Int,
    val sizeOnDisk: Long,
    val studio: String,
    val genres: List<String>,
    val digitalRelease: String?,
    val physicalRelease: String?,
    val inCinemas: String?,
    val movieFile: MovieFile? = null,
    val minimumAvailability: String = "released",
    val rootFolderPath: String = "",
    val tags: List<Int> = emptyList(),
    /** ISO-8601 timestamp when the movie was added to Radarr. */
    val added: String? = null
)
