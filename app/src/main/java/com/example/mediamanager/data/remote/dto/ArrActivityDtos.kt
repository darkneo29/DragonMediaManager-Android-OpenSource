package com.example.mediamanager.data.remote.dto

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

/** Paged `api/v3/history` and `api/v3/blocklist` response shared by Radarr and Sonarr. */
data class ArrActivityPageDto(
    @SerializedName("page") val page: Int?,
    @SerializedName("pageSize") val pageSize: Int?,
    @SerializedName("totalRecords") val totalRecords: Int?,
    @SerializedName("records") val records: List<ArrActivityRecordDto>?
)

data class ArrActivityRecordDto(
    @SerializedName("id") val id: Int,
    @SerializedName("movieId") val movieId: Int?,
    @SerializedName("seriesId") val seriesId: Int?,
    @SerializedName("episodeId") val episodeId: Int?,
    @SerializedName("sourceTitle") val sourceTitle: String?,
    @SerializedName("date") val date: String?,
    @SerializedName("eventType") val eventType: String?,
    @SerializedName("indexer") val indexer: String?,
    @SerializedName("message") val message: String?,
    @SerializedName("data") val data: JsonObject?
)

/** `statusMessages` entries on Radarr/Sonarr queue records. */
data class ArrQueueStatusMessageDto(
    @SerializedName("title") val title: String?,
    @SerializedName("messages") val messages: List<String>?
)
