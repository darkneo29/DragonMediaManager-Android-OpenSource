package com.example.mediamanager.wear.data.dto

import com.google.gson.annotations.SerializedName

data class SeriesLookupDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("year") val year: Int?,
    @SerializedName("tvdbId") val tvdbId: Int?,
    @SerializedName("titleSlug") val titleSlug: String?,
    @SerializedName("images") val images: List<WearImageDto>?
)

data class WearAddSeriesRequest(
    @SerializedName("title") val title: String,
    @SerializedName("tvdbId") val tvdbId: Int,
    @SerializedName("qualityProfileId") val qualityProfileId: Int,
    @SerializedName("rootFolderPath") val rootFolderPath: String,
    @SerializedName("seriesType") val seriesType: String = "standard",
    @SerializedName("seasonFolder") val seasonFolder: Boolean = true,
    @SerializedName("monitored") val monitored: Boolean = true,
    @SerializedName("monitorNewItems") val monitorNewItems: String = "all",
    @SerializedName("addOptions") val addOptions: WearAddSeriesOptions = WearAddSeriesOptions()
)

data class WearAddSeriesOptions(
    @SerializedName("monitor") val monitor: String = "all",
    @SerializedName("searchForMissingEpisodes") val searchForMissingEpisodes: Boolean = true,
    @SerializedName("searchForCutoffUnmetEpisodes") val searchForCutoffUnmetEpisodes: Boolean = false
)
