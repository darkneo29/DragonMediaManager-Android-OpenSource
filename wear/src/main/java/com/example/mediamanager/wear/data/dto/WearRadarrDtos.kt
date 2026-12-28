package com.example.mediamanager.wear.data.dto

import com.google.gson.annotations.SerializedName

data class MovieLookupDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("year") val year: Int?,
    @SerializedName("tmdbId") val tmdbId: Int?,
    @SerializedName("titleSlug") val titleSlug: String?,
    @SerializedName("images") val images: List<WearImageDto>?
)

data class WearImageDto(
    @SerializedName("coverType") val coverType: String?,
    @SerializedName("remoteUrl") val remoteUrl: String?
)

data class WearAddMovieRequest(
    @SerializedName("title") val title: String,
    @SerializedName("tmdbId") val tmdbId: Int,
    @SerializedName("qualityProfileId") val qualityProfileId: Int,
    @SerializedName("rootFolderPath") val rootFolderPath: String,
    @SerializedName("monitored") val monitored: Boolean = true,
    @SerializedName("minimumAvailability") val minimumAvailability: String = "released",
    @SerializedName("addOptions") val addOptions: WearAddMovieOptions = WearAddMovieOptions()
)

data class WearAddMovieOptions(
    @SerializedName("monitor") val monitor: String = "movieOnly",
    @SerializedName("searchForMovie") val searchForMovie: Boolean = true,
    @SerializedName("addMethod") val addMethod: String = "manual"
)

data class WearQualityProfileDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class WearRootFolderDto(
    @SerializedName("id") val id: Int,
    @SerializedName("path") val path: String
)
