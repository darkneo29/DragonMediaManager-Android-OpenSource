package com.example.mediamanager.wear.data.dto

import com.google.gson.annotations.SerializedName

data class WearBazarrBadgesDto(
    @SerializedName("episodes") val episodes: Int?,
    @SerializedName("movies") val movies: Int?
)
