package com.example.mediamanager.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val tmdbRepository: TmdbRepository,
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val unraidRepository: UnraidRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var loadingJob: Job? = null

    init {
        viewModelScope.launch {
            settingsDataStore.apiSettings.distinctUntilChangedBy {
                listOf(it.tmdbToken, it.unraidUrl, it.unraidApiKey, it.radarrUrl,
                    it.radarrApiKey, it.sonarrUrl, it.sonarrApiKey)
            }.collect { settings ->
                loadingJob?.cancel()
                _uiState.value = DashboardUiState(
                    hasLibraryService = settings.isRadarrConfigured || settings.isSonarrConfigured,
                    isTmdbConfigured = settings.isTmdbConfigured,
                    isUnraidConfigured = settings.isUnraidConfigured
                )
                loadingJob = viewModelScope.launch {
                    loadConfiguredContent(
                        isTmdbConfigured = settings.isTmdbConfigured,
                        isUnraidConfigured = settings.isUnraidConfigured,
                        isRadarrConfigured = settings.isRadarrConfigured,
                        isSonarrConfigured = settings.isSonarrConfigured
                    )
                }
            }
        }
    }

    fun refresh() {
        loadingJob?.cancel()
        loadingJob = viewModelScope.launch {
            val settings = settingsDataStore.apiSettings.first()
            loadConfiguredContent(
                isTmdbConfigured = settings.isTmdbConfigured,
                isUnraidConfigured = settings.isUnraidConfigured,
                isRadarrConfigured = settings.isRadarrConfigured,
                isSonarrConfigured = settings.isSonarrConfigured,
                forceRefresh = true
            )
        }
    }

    fun refreshLibrary() = refresh()

    private suspend fun loadConfiguredContent(
        isTmdbConfigured: Boolean,
        isUnraidConfigured: Boolean,
        isRadarrConfigured: Boolean,
        isSonarrConfigured: Boolean,
        forceRefresh: Boolean = false
    ) = supervisorScope {
        val jobs = buildList {
            if (isTmdbConfigured) add(async { loadDashboardContent(forceRefresh) })
            if (isUnraidConfigured) add(async { loadServerStatus() })
            if (isRadarrConfigured) add(async { loadLibraryMovies(forceRefresh) })
            if (isSonarrConfigured) add(async { loadLibraryTVShows(forceRefresh) })
        }
        jobs.awaitAll()
    }

    private suspend fun loadDashboardContent(forceRefresh: Boolean = false) {
        _uiState.update { it.copy(isLoading = true, error = null) }

        // Load all content in parallel using structured concurrency
        lateinit var trendingMoviesResult: Resource<List<com.example.mediamanager.domain.model.TmdbMovie>>
        lateinit var trendingTVShowsResult: Resource<List<com.example.mediamanager.domain.model.TmdbTVShow>>
        lateinit var upcomingMoviesResult: Resource<List<com.example.mediamanager.domain.model.TmdbMovie>>
        lateinit var onTheAirResult: Resource<List<com.example.mediamanager.domain.model.TmdbTVShow>>

        coroutineScope {
            val trendingMoviesDeferred = async { tmdbRepository.getTrendingMovies(forceRefresh) }
            val trendingTVShowsDeferred = async { tmdbRepository.getTrendingTVShows(forceRefresh) }
            val upcomingMoviesDeferred = async { tmdbRepository.getUpcomingMovies(forceRefresh) }
            val onTheAirDeferred = async { tmdbRepository.getOnTheAirTVShows(forceRefresh) }

            trendingMoviesResult = trendingMoviesDeferred.await()
            trendingTVShowsResult = trendingTVShowsDeferred.await()
            upcomingMoviesResult = upcomingMoviesDeferred.await()
            onTheAirResult = onTheAirDeferred.await()
        }

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                trendingMovies = (trendingMoviesResult as? Resource.Success)?.data
                    ?.map { movie ->
                        val inLibrary = state.libraryMovieTmdbIds.contains(movie.id)
                        movie.copy(
                            isInLibrary = inLibrary,
                            libraryId = if (inLibrary) state.libraryMovieIdMap[movie.id] else null
                        )
                    } ?: state.trendingMovies,
                trendingTVShows = (trendingTVShowsResult as? Resource.Success)?.data ?: state.trendingTVShows,
                upcomingMovies = (upcomingMoviesResult as? Resource.Success)?.data
                    ?.map { movie ->
                        val inLibrary = state.libraryMovieTmdbIds.contains(movie.id)
                        movie.copy(
                            isInLibrary = inLibrary,
                            libraryId = if (inLibrary) state.libraryMovieIdMap[movie.id] else null
                        )
                    } ?: state.upcomingMovies,
                onTheAirTVShows = (onTheAirResult as? Resource.Success)?.data ?: state.onTheAirTVShows,
                error = when {
                    trendingMoviesResult is Resource.Error -> trendingMoviesResult.message
                    trendingTVShowsResult is Resource.Error -> trendingTVShowsResult.message
                    upcomingMoviesResult is Resource.Error -> upcomingMoviesResult.message
                    onTheAirResult is Resource.Error -> onTheAirResult.message
                    else -> null
                }
            )
        }

        // Fetch external IDs for TV shows in the background to enable library matching
        fetchTVShowExternalIds()
    }

    private suspend fun fetchTVShowExternalIds() {
        val currentState = _uiState.value
        val allTVShows = currentState.trendingTVShows + currentState.onTheAirTVShows
        val showsNeedingIds = allTVShows.distinctBy { it.id }.filter { it.tvdbId == null }

        if (showsNeedingIds.isEmpty()) return

        // Fetch external IDs in parallel, collect all results first, then update state once
        val lookupGate = Semaphore(permits = 4)
        val externalIdResults = supervisorScope {
            showsNeedingIds.map { show ->
                async {
                    lookupGate.withPermit {
                        when (val result = tmdbRepository.getTVShowExternalIds(show.id)) {
                            is Resource.Success -> show.id to result.data
                            else -> null
                        }
                    }
                }
            }.awaitAll().filterNotNull()
        }

        if (externalIdResults.isEmpty()) return

        // Build a map of show TMDB ID -> TVDB ID from all results
        val tvdbIdMap = externalIdResults
            .mapNotNull { (tmdbId, tvdbId) -> tvdbId?.let { tmdbId to it } }
            .toMap()

        // Apply all updates in a single state mutation
        _uiState.update { state ->
            state.copy(
                trendingTVShows = state.trendingTVShows.map { s ->
                    val tvdbId = tvdbIdMap[s.id] ?: return@map s
                    val inLibrary = state.libraryTVShowTvdbIds.contains(tvdbId)
                    val libraryId = if (inLibrary) state.libraryTVShowIdMap[tvdbId] else null
                    s.copy(tvdbId = tvdbId, isInLibrary = inLibrary, libraryId = libraryId)
                },
                onTheAirTVShows = state.onTheAirTVShows.map { s ->
                    val tvdbId = tvdbIdMap[s.id] ?: return@map s
                    val inLibrary = state.libraryTVShowTvdbIds.contains(tvdbId)
                    val libraryId = if (inLibrary) state.libraryTVShowIdMap[tvdbId] else null
                    s.copy(tvdbId = tvdbId, isInLibrary = inLibrary, libraryId = libraryId)
                }
            )
        }
    }

    private suspend fun loadServerStatus() {
        coroutineScope {
            val systemInfoDeferred = async {
                unraidRepository.getSystemInfo()
            }
            val arrayStatusDeferred = async {
                unraidRepository.getArrayStatus()
            }

            val systemInfoResult = systemInfoDeferred.await()
            val arrayStatusResult = arrayStatusDeferred.await()

            _uiState.update { state ->
                var updated = when (systemInfoResult) {
                    is Resource.Success -> state.copy(
                        serverOnline = systemInfoResult.data?.isOnline ?: false,
                        serverHostname = systemInfoResult.data?.hostname
                    )
                    is Resource.Error -> state.copy(
                        serverOnline = false,
                        serverHostname = null
                    )
                    is Resource.Loading -> state
                }
                if (arrayStatusResult is Resource.Success) {
                    arrayStatusResult.data?.let { array ->
                        updated = updated.copy(
                            serverStorageUsed = array.usedCapacity,
                            serverStorageTotal = array.totalCapacity,
                            serverStoragePercent = array.usedPercent
                        )
                    }
                }
                updated
            }
        }
    }

    private suspend fun loadLibraryMovies(forceRefresh: Boolean = false) {
        when (val result = radarrRepository.getMovies(forceRefresh)) {
            is Resource.Success -> {
                val tmdbIds = result.data?.map { it.tmdbId }?.toSet() ?: emptySet()
                // Build map of TMDB ID -> Radarr movie ID for navigation
                val idMap = result.data
                    ?.associate { it.tmdbId to it.id }
                    ?: emptyMap()
                _uiState.update { state ->
                    state.copy(
                        movies = result.data.orEmpty(),
                        movieError = null,
                        libraryMovieTmdbIds = tmdbIds,
                        libraryMovieIdMap = idMap,
                        // Update existing movies with library status and library ID
                        trendingMovies = state.trendingMovies.map { movie ->
                            val inLibrary = tmdbIds.contains(movie.id)
                            movie.copy(
                                isInLibrary = inLibrary,
                                libraryId = if (inLibrary) idMap[movie.id] else null
                            )
                        },
                        upcomingMovies = state.upcomingMovies.map { movie ->
                            val inLibrary = tmdbIds.contains(movie.id)
                            movie.copy(
                                isInLibrary = inLibrary,
                                libraryId = if (inLibrary) idMap[movie.id] else null
                            )
                        }
                    )
                }
            }
            is Resource.Error -> _uiState.update {
                if (result.isAccessDenied) it.copy(
                    movies = emptyList(), movieError = result.message,
                    libraryMovieTmdbIds = emptySet(), libraryMovieIdMap = emptyMap(),
                    trendingMovies = it.trendingMovies.map { row -> row.copy(isInLibrary = false, libraryId = null) },
                    upcomingMovies = it.upcomingMovies.map { row -> row.copy(isInLibrary = false, libraryId = null) }
                ) else it.copy(movies = result.data ?: it.movies, movieError = result.message)
            }
            is Resource.Loading -> Unit
        }
    }

    private suspend fun loadLibraryTVShows(forceRefresh: Boolean = false) {
        when (val result = sonarrRepository.getSeries(forceRefresh)) {
            is Resource.Success -> {
                val tvdbIds = result.data?.map { it.tvdbId }?.toSet() ?: emptySet()
                // Build map of TVDB ID -> Sonarr series ID for navigation
                val idMap = result.data
                    ?.associate { it.tvdbId to it.id }
                    ?: emptyMap()
                _uiState.update { state ->
                    state.copy(
                        series = result.data.orEmpty(),
                        showError = null,
                        libraryTVShowTvdbIds = tvdbIds,
                        libraryTVShowIdMap = idMap,
                        // Update existing TV shows with library status if they have tvdbId
                        trendingTVShows = state.trendingTVShows.map { show ->
                            val tvdbId = show.tvdbId
                            val inLibrary = tvdbId != null && tvdbIds.contains(tvdbId)
                            show.copy(
                                isInLibrary = inLibrary,
                                libraryId = if (inLibrary) tvdbId?.let { idMap[it] } else null
                            )
                        },
                        onTheAirTVShows = state.onTheAirTVShows.map { show ->
                            val tvdbId = show.tvdbId
                            val inLibrary = tvdbId != null && tvdbIds.contains(tvdbId)
                            show.copy(
                                isInLibrary = inLibrary,
                                libraryId = if (inLibrary) tvdbId?.let { idMap[it] } else null
                            )
                        }
                    )
                }
            }
            is Resource.Error -> _uiState.update {
                if (result.isAccessDenied) it.copy(
                    series = emptyList(), showError = result.message,
                    libraryTVShowTvdbIds = emptySet(), libraryTVShowIdMap = emptyMap(),
                    trendingTVShows = it.trendingTVShows.map { row -> row.copy(isInLibrary = false, libraryId = null) },
                    onTheAirTVShows = it.onTheAirTVShows.map { row -> row.copy(isInLibrary = false, libraryId = null) }
                ) else it.copy(series = result.data ?: it.series, showError = result.message)
            }
            is Resource.Loading -> Unit
        }
    }
}
