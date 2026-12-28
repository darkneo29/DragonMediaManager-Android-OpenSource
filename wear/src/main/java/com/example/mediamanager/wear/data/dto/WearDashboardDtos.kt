package com.example.mediamanager.wear.data.dto

import com.google.gson.annotations.SerializedName

/** Library list entry; only the id is mapped so large libraries stay cheap to hold in memory. */
data class WearLibraryItemDto(
    @SerializedName("id") val id: Int?
)

data class WearRadarrCalendarDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("title") val title: String?,
    @SerializedName("inCinemas") val inCinemas: String?,
    @SerializedName("digitalRelease") val digitalRelease: String?,
    @SerializedName("physicalRelease") val physicalRelease: String?,
    @SerializedName("hasFile") val hasFile: Boolean?
)

data class WearSonarrCalendarDto(
    @SerializedName("id") val id: Int?,
    @SerializedName("seriesId") val seriesId: Int?,
    @SerializedName("title") val title: String?,
    @SerializedName("seasonNumber") val seasonNumber: Int?,
    @SerializedName("episodeNumber") val episodeNumber: Int?,
    @SerializedName("airDateUtc") val airDateUtc: String?,
    @SerializedName("hasFile") val hasFile: Boolean?,
    @SerializedName("series") val series: WearSeriesRefDto?
)

data class WearSeriesRefDto(
    @SerializedName("title") val title: String?
)

data class WearSabQueueResponseDto(
    @SerializedName("queue") val queue: WearSabQueueDto?,
    @SerializedName("error") val error: String?
)

data class WearSabQueueDto(
    @SerializedName("status") val status: String?,
    @SerializedName("paused") val paused: Boolean?,
    @SerializedName("kbpersec") val kbpersec: String?,
    @SerializedName("noofslots_total") val noofSlotsTotal: Int?,
    @SerializedName("timeleft") val timeleft: String?,
    @SerializedName("slots") val slots: List<WearSabSlotDto>?
)

data class WearSabSlotDto(
    @SerializedName("nzo_id") val nzoId: String?,
    @SerializedName("filename") val filename: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("percentage") val percentage: String?,
    @SerializedName("timeleft") val timeleft: String?
)

data class WearSabActionDto(
    @SerializedName("status") val status: Boolean?,
    @SerializedName("error") val error: String?
)
