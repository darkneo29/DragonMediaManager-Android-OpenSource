package com.example.mediamanager.ui.screens.dashboard

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow

data class DashboardUiState(
    val isLoading: Boolean = false,
    val hasLibraryService: Boolean = false,
    val movies: List<Movie> = emptyList(),
    val series: List<Series> = emptyList(),
    val movieError: String? = null,
    val showError: String? = null,
    val isTmdbConfigured: Boolean = false,
    val isUnraidConfigured: Boolean = false,
    val error: String? = null,

    // Server status (quick summary)
    val serverOnline: Boolean = false,
    val serverHostname: String? = null,
    val serverStorageUsed: Long = 0,
    val serverStorageTotal: Long = 0,
    val serverStoragePercent: Int = 0,

    // Trending content from TMDB
    val trendingMovies: List<TmdbMovie> = emptyList(),
    val trendingTVShows: List<TmdbTVShow> = emptyList(),
    val upcomingMovies: List<TmdbMovie> = emptyList(),
    val onTheAirTVShows: List<TmdbTVShow> = emptyList(),

    // Library items from Radarr/Sonarr (for "in library" badges and navigation)
    val libraryMovieTmdbIds: Set<Int> = emptySet(),
    val libraryTVShowTvdbIds: Set<Int> = emptySet(),
    // Maps for navigating to library edit screens (TMDB ID -> Radarr ID, TVDB ID -> Sonarr ID)
    val libraryMovieIdMap: Map<Int, Int> = emptyMap(),
    val libraryTVShowIdMap: Map<Int, Int> = emptyMap()
)
