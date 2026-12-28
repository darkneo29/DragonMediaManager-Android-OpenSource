package com.example.mediamanager.wear.data.api

import com.example.mediamanager.wear.data.dto.WearBazarrBadgesDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

/**
 * Minimal Bazarr API for Wear OS — only fetches wanted subtitle counts
 * for displaying a badge on the home screen.
 */
interface WearBazarrApiService {

    @GET("api/badges")
    suspend fun getWantedCounts(
        @Header("X-API-KEY") apiKey: String
    ): Response<WearBazarrBadgesDto>
}
