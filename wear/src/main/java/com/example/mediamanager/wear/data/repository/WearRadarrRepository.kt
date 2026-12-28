package com.example.mediamanager.wear.data.repository

import com.example.mediamanager.wear.data.dto.MovieLookupDto
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import com.example.mediamanager.wear.util.WearResource

interface WearRadarrRepository {
    suspend fun lookupMovie(term: String): WearResource<List<MovieLookupDto>>
    suspend fun addMovie(title: String, tmdbId: Int, qualityProfileId: Int, rootFolderPath: String): WearResource<MovieLookupDto>
    suspend fun getQualityProfiles(): WearResource<List<WearQualityProfileDto>>
    suspend fun getRootFolders(): WearResource<List<WearRootFolderDto>>
}
