package com.example.mediamanager.domain.model

data class MovieFile(
    val id: Int,
    val relativePath: String,
    val path: String,
    val size: Long,
    val dateAdded: String,
    val qualityName: String,
    val videoCodec: String,
    val audioCodec: String,
    val audioChannels: String,
    val resolution: String,
    val releaseGroup: String,
    val audioLanguages: String,
    val subtitles: String,
    val qualityResolution: Int = 0,
    val runTime: String = ""
)

data class MovieRelease(
    val guid: String,
    val quality: String,
    val title: String,
    val size: Long,
    val age: Int,
    val indexer: String,
    val indexerId: Int,
    val seeders: Int?,
    val leechers: Int?,
    val protocol: String,
    val rejected: Boolean,
    val rejections: List<String>,
    val customFormatScore: Int,
    val releaseGroup: String
)

data class MovieHistoryRecord(
    val id: Int,
    val sourceTitle: String,
    val quality: String,
    val eventType: String,
    val date: String,
    val indexer: String?,
    val releaseGroup: String?
)
