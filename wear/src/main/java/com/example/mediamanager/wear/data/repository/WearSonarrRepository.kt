package com.example.mediamanager.wear.data.repository

import com.example.mediamanager.wear.data.dto.SeriesLookupDto
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import com.example.mediamanager.wear.util.WearResource

interface WearSonarrRepository {
    suspend fun lookupSeries(term: String): WearResource<List<SeriesLookupDto>>
    suspend fun addSeries(title: String, tvdbId: Int, qualityProfileId: Int, rootFolderPath: String): WearResource<SeriesLookupDto>
    suspend fun getQualityProfiles(): WearResource<List<WearQualityProfileDto>>
    suspend fun getRootFolders(): WearResource<List<WearRootFolderDto>>
}
