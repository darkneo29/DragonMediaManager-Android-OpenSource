package com.example.mediamanager.domain.model

data class Episode(
    val id: Int,
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val airDate: String?,
    val overview: String,
    val hasFile: Boolean,
    val monitored: Boolean,
    val grabbed: Boolean,
    val episodeFileId: Int? = null,
    val airDateUtc: String? = null
)

data class CommandResult(
    val id: Int,
    val name: String,
    val status: String,
    val message: String?
)
