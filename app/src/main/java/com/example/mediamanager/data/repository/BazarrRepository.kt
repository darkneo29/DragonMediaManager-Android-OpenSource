package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.BazarrEpisodeSubtitleState
import com.example.mediamanager.domain.model.BazarrMovieSubtitleState
import com.example.mediamanager.domain.model.BazarrWantedCounts
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.BazarrWantedResult
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.flow.SharedFlow

interface BazarrRepository {
    /** Emitted whenever a subtitle download completes, signalling other screens to refresh. */
    val subtitleDataChanged: SharedFlow<Unit>

    suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean>
    suspend fun getSystemStatus(): Resource<String>
    suspend fun getWantedMovies(start: Int = 0, length: Int = -1): Resource<BazarrWantedResult<BazarrWantedItem.Movie>>
    suspend fun getWantedEpisodes(start: Int = 0, length: Int = -1): Resource<BazarrWantedResult<BazarrWantedItem.Episode>>
    suspend fun getMovieSubtitleState(radarrId: Int, forceRefresh: Boolean = false): Resource<BazarrMovieSubtitleState>
    suspend fun getEpisodeSubtitleStates(seriesId: Int, forceRefresh: Boolean = false): Resource<List<BazarrEpisodeSubtitleState>>
    suspend fun searchMissingMovieSubtitles(radarrId: Int): Resource<Unit>
    suspend fun searchMissingSeriesSubtitles(seriesId: Int): Resource<Unit>
    suspend fun downloadMovieSubtitle(radarrId: Int, languageCode2: String, forced: Boolean, hi: Boolean): Resource<Unit>
    suspend fun downloadEpisodeSubtitle(
        seriesId: Int,
        episodeId: Int,
        languageCode2: String,
        forced: Boolean,
        hi: Boolean
    ): Resource<Unit>
    suspend fun getWantedCounts(): Resource<BazarrWantedCounts>
}
