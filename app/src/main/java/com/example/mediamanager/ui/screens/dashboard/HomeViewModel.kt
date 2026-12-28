package com.example.mediamanager.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.releaseradar.ReleaseEvent
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import com.example.mediamanager.domain.releaseradar.ReleaseRadarSelection
import com.example.mediamanager.util.Resource
import com.example.mediamanager.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** State for the iOS-style Home screen (library counts, Release Radar, Coming Soon, Recently Added). */
data class HomeUiState(
    val isRadarrConfigured: Boolean = false,
    val isSonarrConfigured: Boolean = false,
    /** True until the first load finishes; drives the initial spinner when nothing is cached. */
    val isInitialLoad: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val radarrUnavailable: Boolean = false,
    val sonarrUnavailable: Boolean = false,
    val radarrOffline: Boolean = false,
    val sonarrOffline: Boolean = false,
    val movies: List<Movie> = emptyList(),
    val series: List<Series> = emptyList(),
    /** All Release Radar events in the 30-day Home window (unfiltered). */
    val windowEvents: List<ReleaseEvent> = emptyList(),
    val selection: ReleaseRadarSelection = ReleaseRadarSelection(),
    /** Sonarr series ID → "Season Finale" etc. for followed shows. */
    val showLabels: Map<Int, String> = emptyMap(),
    val comingSoon: List<ReleaseRadar.LibraryCard> = emptyList(),
    val recentlyAdded: List<ReleaseRadar.LibraryCard> = emptyList(),
    val today: LocalDate = LocalDate.now()
) {
    val isConfigured: Boolean get() = isRadarrConfigured || isSonarrConfigured
    val hasData: Boolean get() = movies.isNotEmpty() || series.isNotEmpty()
    val showInitialSpinner: Boolean get() = isConfigured && isInitialLoad && !hasData
    val blockingError: String? get() = error?.takeIf { !hasData && !isInitialLoad }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val releaseRadarRepository: ReleaseRadarRepository,
    private val widgetUpdater: WidgetUpdater
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var labelsJob: Job? = null
    /** Series ID → (nextAiring snapshot, computed label) so toggling one follow doesn't refetch all shows. */
    private val cachedShowLabels = mutableMapOf<Int, Pair<String?, String?>>()

    init {
        viewModelScope.launch {
            settingsDataStore.apiSettings
                .distinctUntilChangedBy { listOf(it.radarrUrl, it.radarrApiKey, it.sonarrUrl, it.sonarrApiKey) }
                .collect { settings ->
                    loadJob?.cancel()
                    labelsJob?.cancel()
                    cachedShowLabels.clear()
                    _uiState.update {
                        HomeUiState(
                            isRadarrConfigured = settings.isRadarrConfigured,
                            isSonarrConfigured = settings.isSonarrConfigured,
                            selection = it.selection,
                            isInitialLoad = settings.isRadarrConfigured || settings.isSonarrConfigured
                        )
                    }
                    load(forceRefresh = false)
                }
        }
        viewModelScope.launch {
            combine(
                releaseRadarRepository.followedMovieIds,
                releaseRadarRepository.followedSeriesIds,
                releaseRadarRepository.enabledFilters
            ) { movies, series, filters ->
                ReleaseRadarSelection(movies, series, filters.ifEmpty { ReleaseRadarFilter.entries.toSet() })
            }.distinctUntilChanged().collect { selection ->
                val followedChanged = selection.followedSeriesIds != _uiState.value.selection.followedSeriesIds
                _uiState.update { it.copy(selection = selection) }
                if (followedChanged) refreshShowLabels(forceRefresh = false)
            }
        }
    }

    /** Pull-to-refresh / Try Again: bypass caches and refresh the home-screen widget afterwards. */
    fun refresh() = load(forceRefresh = true)

    /** A library mutation happened elsewhere (add/delete): reload from the server. */
    fun onLibraryUpdated() = load(forceRefresh = true)

    fun toggleFilter(filter: ReleaseRadarFilter) {
        val enabled = filter !in _uiState.value.selection.enabledFilters
        if (_uiState.value.selection.toggled(filter) == null) return
        viewModelScope.launch {
            releaseRadarRepository.setFilterEnabled(filter, enabled)
            widgetUpdater.requestRefresh()
        }
    }

    fun showAllFilters() {
        val missing = ReleaseRadarFilter.entries - _uiState.value.selection.enabledFilters
        if (missing.isEmpty()) return
        viewModelScope.launch {
            missing.forEach { releaseRadarRepository.setFilterEnabled(it, true) }
            widgetUpdater.requestRefresh()
        }
    }

    private fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        val state = _uiState.value
        if (!state.isConfigured) {
            labelsJob?.cancel()
            _uiState.update { it.copy(isInitialLoad = false, isRefreshing = false, showLabels = emptyMap()) }
            return
        }
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = forceRefresh, error = null, today = LocalDate.now()) }
            val today = LocalDate.now()
            val (movies, series, calendar) = coroutineScope {
                val moviesDeferred = async {
                    if (state.isRadarrConfigured) radarrRepository.getMovies(forceRefresh) else null
                }
                val seriesDeferred = async {
                    if (state.isSonarrConfigured) sonarrRepository.getSeries(forceRefresh) else null
                }
                val calendarDeferred = async {
                    if (!state.isSonarrConfigured) null
                    else (sonarrRepository.getCalendarEpisodes(
                        today.format(DateTimeFormatter.ISO_LOCAL_DATE),
                        today.plusDays(ReleaseRadar.WINDOW_DAYS + 1).format(DateTimeFormatter.ISO_LOCAL_DATE)
                    ) as? Resource.Success)?.data
                }
                Triple(moviesDeferred.await(), seriesDeferred.await(), calendarDeferred.await())
            }

            val current = _uiState.value
            val resolvedMovies = if (movies is Resource.Error && movies.isAccessDenied) emptyList()
                else movies?.data ?: current.movies
            val resolvedSeries = if (series is Resource.Error && series.isAccessDenied) emptyList()
                else series?.data ?: current.series
            val (events, comingSoon, recentlyAdded) = withContext(Dispatchers.Default) {
                val tvEvents = calendar?.let { ReleaseRadar.eventsFromCalendar(it, resolvedSeries) }
                    ?: ReleaseRadar.eventsFromNextAiring(resolvedSeries)
                val builtEvents = ReleaseRadar.windowEvents(
                    ReleaseRadar.eventsFromMovies(resolvedMovies) + tvEvents,
                    today
                )
                Triple(
                    builtEvents,
                    ReleaseRadar.comingSoonCards(resolvedMovies, resolvedSeries),
                    ReleaseRadar.recentlyAddedCards(resolvedMovies, resolvedSeries)
                )
            }

            _uiState.update {
                it.copy(
                    isInitialLoad = false,
                    isRefreshing = false,
                    error = listOfNotNull(movies?.message, series?.message).joinToString("\n").ifBlank { null },
                    radarrUnavailable = movies is Resource.Error && movies.data == null && resolvedMovies.isEmpty(),
                    sonarrUnavailable = series is Resource.Error && series.data == null && resolvedSeries.isEmpty(),
                    radarrOffline = movies is Resource.Error && !movies.isAccessDenied &&
                        (movies.isOffline || current.radarrOffline),
                    sonarrOffline = series is Resource.Error && !series.isAccessDenied &&
                        (series.isOffline || current.sonarrOffline),
                    movies = resolvedMovies,
                    series = resolvedSeries,
                    windowEvents = events,
                    comingSoon = comingSoon,
                    recentlyAdded = recentlyAdded,
                    today = today
                )
            }
            refreshShowLabels(forceRefresh = forceRefresh)
            if (forceRefresh) widgetUpdater.requestRefresh()
        }
    }

    /** Port of iOS `loadFollowedShowEventLabels`: inspects followed shows' episode lists, reusing cached entries. */
    private fun refreshShowLabels(forceRefresh: Boolean = false) {
        labelsJob?.cancel()
        val state = _uiState.value
        if (!state.isSonarrConfigured || state.sonarrOffline) {
            _uiState.update { it.copy(showLabels = emptyMap()) }
            return
        }
        val followed = state.series.filter { it.id in state.selection.followedSeriesIds && it.nextAiring != null }
        if (followed.isEmpty()) {
            _uiState.update { it.copy(showLabels = emptyMap()) }
            return
        }
        if (forceRefresh) {
            cachedShowLabels.clear()
        }
        val cachedForFollowed = buildMap {
            followed.forEach { show ->
                val entry = cachedShowLabels[show.id]
                if (entry != null && entry.first == show.nextAiring) {
                    entry.second?.let { put(show.id, it) }
                }
            }
        }
        val toFetch = followed.filter { show ->
            val entry = cachedShowLabels[show.id]
            entry == null || entry.first != show.nextAiring
        }
        if (cachedForFollowed != state.showLabels) {
            _uiState.update { it.copy(showLabels = cachedForFollowed) }
        }
        if (toFetch.isEmpty()) return

        labelsJob = viewModelScope.launch {
            val gate = Semaphore(permits = 4)
            val fetched = coroutineScope {
                toFetch.map { show ->
                    async {
                        gate.withPermit {
                            val result = sonarrRepository.getAllEpisodes(show.id) as? Resource.Success
                            result?.data?.let { episodes ->
                                val label = withContext(Dispatchers.Default) {
                                    ReleaseRadar.followedShowLabel(episodes)
                                }
                                Triple(show.id, show.nextAiring, label)
                            }
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            fetched.forEach { (id, nextAiring, label) ->
                cachedShowLabels[id] = nextAiring to label
            }
            val currentFollowedIds = _uiState.value.selection.followedSeriesIds
            val mergedLabels = buildMap {
                _uiState.value.series.forEach { show ->
                    if (show.id in currentFollowedIds && show.nextAiring != null) {
                        val entry = cachedShowLabels[show.id]
                        if (entry != null && entry.first == show.nextAiring) {
                            entry.second?.let { put(show.id, it) }
                        }
                    }
                }
            }
            _uiState.update { it.copy(showLabels = mergedLabels) }
        }
    }
}
