package com.example.mediamanager.ui.screens.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbMovieList
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.TmdbTVList
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.ui.addmedia.DISCOVER_SEARCH_DEBOUNCE_MS
import com.example.mediamanager.ui.addmedia.LibraryIndex
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DiscoverMovieSection(val list: TmdbMovieList, val title: String, val subtitle: String) {
    TRENDING(TmdbMovieList.TRENDING, "Trending Movies", "Popular this week"),
    POPULAR(TmdbMovieList.POPULAR, "Popular Movies", "What everyone's watching"),
    TOP_RATED(TmdbMovieList.TOP_RATED, "Top Rated Movies", "Highest rated of all time"),
    NOW_PLAYING(TmdbMovieList.NOW_PLAYING, "Now Playing", "Currently in theaters"),
    UPCOMING(TmdbMovieList.UPCOMING, "Upcoming Movies", "Coming soon to theaters")
}

enum class DiscoverTVSection(val list: TmdbTVList, val title: String, val subtitle: String) {
    TRENDING(TmdbTVList.TRENDING, "Trending TV Shows", "What everyone's watching"),
    POPULAR(TmdbTVList.POPULAR, "Popular TV Shows", "Trending series right now"),
    TOP_RATED(TmdbTVList.TOP_RATED, "Top Rated TV Shows", "The best series ever made"),
    ON_THE_AIR(TmdbTVList.ON_THE_AIR, "On The Air", "Currently airing series"),
    AIRING_TODAY(TmdbTVList.AIRING_TODAY, "Airing Today", "New episodes today")
}

data class DiscoverUiState(
    val isConfigLoaded: Boolean = false,
    val isTmdbConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val movieSections: Map<DiscoverMovieSection, List<TmdbMovie>> = emptyMap(),
    val tvSections: Map<DiscoverTVSection, List<TmdbTVShow>> = emptyMap(),
    val library: LibraryIndex = LibraryIndex(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchedMovies: List<TmdbMovie> = emptyList(),
    val searchedShows: List<TmdbTVShow> = emptyList(),
    val searchError: String? = null,
    val quickAddMovie: TmdbMovie? = null,
    val quickAddShow: TmdbTVShow? = null
) {
    val hasData: Boolean
        get() = movieSections.values.any { it.isNotEmpty() } || tvSections.values.any { it.isNotEmpty() }

    val isSearchActive: Boolean get() = searchQuery.isNotBlank()

    fun movieLibraryId(movie: TmdbMovie): Int? = library.movieLibraryId(movie.id)

    fun showLibraryId(show: TmdbTVShow): Int? = library.seriesLibraryId(show.tvdbId, show.name, show.year)
}

/** Discover's own ViewModel (kept separate from DashboardViewModel). */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val tmdbRepository: TmdbRepository,
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var libraryJob: Job? = null

    init {
        viewModelScope.launch {
            val settingsFlow = try {
                settingsRepository.settings
            } catch (_: RuntimeException) {
                null
            }
            if (settingsFlow == null) {
                refresh(forceRefresh = false)
                return@launch
            }
            settingsFlow
                .distinctUntilChangedBy {
                    listOf(it.tmdbToken, it.radarrUrl, it.radarrApiKey, it.sonarrUrl, it.sonarrApiKey)
                }
                .collect { settings ->
                    if (!settings.isTmdbConfigured) {
                        loadJob?.cancel()
                        searchJob?.cancel()
                        libraryJob?.cancel()
                        _uiState.value = DiscoverUiState(
                            isConfigLoaded = true,
                            isTmdbConfigured = false
                        )
                    } else {
                        refresh(forceRefresh = false)
                    }
                }
        }
    }

    fun refresh(forceRefresh: Boolean = true) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val settings = settingsRepository.getCurrentSettings()
            _uiState.update {
                it.copy(
                    isConfigLoaded = true,
                    isTmdbConfigured = settings.isTmdbConfigured,
                    isLoading = settings.isTmdbConfigured,
                    errorMessage = null
                )
            }
            if (!settings.isTmdbConfigured) return@launch

            val movieJobs = DiscoverMovieSection.entries.map { section ->
                async { section to tmdbRepository.getMovieList(section.list, forceRefresh) }
            }
            val tvJobs = DiscoverTVSection.entries.map { section ->
                async { section to tmdbRepository.getTVShowList(section.list, forceRefresh) }
            }
            val libraryDeferred = async { loadLibrary(forceRefresh, settings.isRadarrConfigured, settings.isSonarrConfigured) }

            val movieResults = movieJobs.awaitAll()
            val tvResults = tvJobs.awaitAll()
            val library = libraryDeferred.await()
            val movies = movieResults.mapNotNull { (section, result) -> (result as? Resource.Success)?.data?.let { section to it } }.toMap()
            val shows = tvResults.mapNotNull { (section, result) -> (result as? Resource.Success)?.data?.let { section to it } }.toMap()
            val firstError = (movieResults.map { it.second } + tvResults.map { it.second })
                .firstOrNull { it is Resource.Error }?.message

            _uiState.update { state ->
                val mergedMovies = state.movieSections + movies
                val mergedShows = state.tvSections + shows
                val hasAnyData = mergedMovies.values.any { it.isNotEmpty() } || mergedShows.values.any { it.isNotEmpty() }
                state.copy(
                    isLoading = false,
                    movieSections = mergedMovies,
                    tvSections = mergedShows,
                    library = library ?: state.library,
                    errorMessage = if (!hasAnyData) {
                        "Failed to load from TMDB: ${firstError ?: "No results"}"
                    } else null
                )
            }
        }
    }

    /** Re-fetches only the library (after an add/delete elsewhere). */
    fun refreshLibrary() {
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            val settings = settingsRepository.getCurrentSettings()
            loadLibrary(true, settings.isRadarrConfigured, settings.isSonarrConfigured)?.let { library ->
                _uiState.update { it.copy(library = library) }
            }
        }
    }

    private suspend fun loadLibrary(forceRefresh: Boolean, radarr: Boolean, sonarr: Boolean): LibraryIndex? = coroutineScope {
        val moviesDeferred = async {
            if (radarr) (radarrRepository.getMovies(forceRefresh) as? Resource.Success)?.data else emptyList()
        }
        val seriesDeferred = async {
            if (sonarr) (sonarrRepository.getSeries(forceRefresh) as? Resource.Success)?.data else emptyList()
        }
        val movies = moviesDeferred.await()
        val series = seriesDeferred.await()
        if (movies == null && series == null) return@coroutineScope null
        val current = _uiState.value.library
        val fresh = LibraryIndex.from(movies.orEmpty(), series.orEmpty())
        // Keep previously known entries for a service whose fetch failed.
        fresh.copy(
            moviesByTmdbId = if (movies == null) current.moviesByTmdbId else fresh.moviesByTmdbId,
            seriesByTvdbId = if (series == null) current.seriesByTvdbId else fresh.seriesByTvdbId,
            seriesByTitleYear = if (series == null) current.seriesByTitleYear else fresh.seriesByTitleYear
        )
    }

    // ---- Search (350ms debounce, TMDB "Top matches") -------------------------------------

    fun onSearchQueryChange(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    isSearching = false,
                    searchedMovies = emptyList(),
                    searchedShows = emptyList(),
                    searchError = null
                )
            }
            return
        }
        _uiState.update { it.copy(searchQuery = query, isSearching = true, searchError = null) }
        searchJob = viewModelScope.launch {
            delay(DISCOVER_SEARCH_DEBOUNCE_MS)
            val movies = async { tmdbRepository.searchMovies(trimmed) }
            val shows = async { tmdbRepository.searchTVShows(trimmed) }
            val movieResult = movies.await()
            val showResult = shows.await()
            _uiState.update { state ->
                if (state.searchQuery.trim() != trimmed) return@update state
                if (movieResult is Resource.Error && showResult is Resource.Error) {
                    state.copy(
                        isSearching = false,
                        searchedMovies = emptyList(),
                        searchedShows = emptyList(),
                        searchError = "Search failed: ${movieResult.message}"
                    )
                } else {
                    state.copy(
                        isSearching = false,
                        searchedMovies = (movieResult as? Resource.Success)?.data.orEmpty(),
                        searchedShows = (showResult as? Resource.Success)?.data.orEmpty()
                    )
                }
            }
        }
    }

    fun clearSearch() = onSearchQueryChange("")

    // ---- Quick Add ------------------------------------------------------------------------

    fun openQuickAdd(movie: TmdbMovie) = _uiState.update { it.copy(quickAddMovie = movie) }

    fun openQuickAdd(show: TmdbTVShow) = _uiState.update { it.copy(quickAddShow = show) }

    fun dismissQuickAdd() = _uiState.update { it.copy(quickAddMovie = null, quickAddShow = null) }

    /** Optimistic library update after a Quick Add. */
    fun markMovieAdded(tmdbId: Int, libraryId: Int) {
        _uiState.update { it.copy(library = it.library.withMovie(tmdbId, libraryId)) }
    }

    fun markShowAdded(show: TmdbTVShow, libraryId: Int) {
        _uiState.update { it.copy(library = it.library.withSeries(show.tvdbId, show.name, show.year, libraryId)) }
    }
}
