package com.example.mediamanager.domain.model

data class SonarrCalendarEpisode(
    val id: Int,
    val seriesId: Int,
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val episodeTitle: String,
    val airDate: String?,
    val posterUrl: String?
)
