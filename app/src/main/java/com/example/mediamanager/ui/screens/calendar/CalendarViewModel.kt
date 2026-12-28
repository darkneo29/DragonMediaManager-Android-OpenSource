package com.example.mediamanager.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import com.example.mediamanager.domain.releaseradar.ReleaseRadarSelection
import com.example.mediamanager.util.Resource
import com.example.mediamanager.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Month calendar of library releases (iOS `CalendarView`): theatrical/digital/physical dates of
 * monitored Radarr movies plus Sonarr calendar episodes for the visible month (±7 days).
 */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val releaseRadarRepository: ReleaseRadarRepository,
    private val widgetUpdater: WidgetUpdater
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var settingsKey: SettingsKey? = null
    private var loadedMonth: YearMonth? = null
    private var loadingMonth: YearMonth? = null

    private data class SettingsKey(val radarr: Boolean, val sonarr: Boolean, val values: List<String>)

    init {
        viewModelScope.launch {
            settingsDataStore.apiSettings
                .map {
                    SettingsKey(
                        radarr = it.isRadarrConfigured,
                        sonarr = it.isSonarrConfigured,
                        values = listOf(it.radarrUrl, it.radarrApiKey, it.sonarrUrl, it.sonarrApiKey)
                    )
                }
                .distinctUntilChanged()
                .collect { key ->
                    settingsKey = key
                    loadJob?.cancel()
                    loadedMonth = null
                    loadingMonth = null
                    val configured = key.radarr || key.sonarr
                    _uiState.update {
                        it.copy(
                            isConfigured = configured,
                            isLoading = false,
                            offlineMovies = emptyList(),
                            offlineShows = emptyList(),
                            events = emptyList(),
                            eventsByDate = emptyMap(),
                            error = null
                        )
                    }
                    if (configured) load(forceRefresh = false)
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
                val currentEvents = _uiState.value.events
                val grouped = withContext(Dispatchers.Default) {
                    buildEventsByDate(currentEvents, selection)
                }
                _uiState.update { state ->
                    val resolvedGrouped = if (state.events === currentEvents) {
                        grouped
                    } else {
                        buildEventsByDate(state.events, selection)
                    }
                    state.copy(selection = selection, eventsByDate = resolvedGrouped)
                }
            }
        }
    }

    fun refresh() = load(forceRefresh = true)

    fun selectDate(date: LocalDate) {
        // Like iOS, tapping a leading/trailing day selects it without changing month; the loaded
        // range already spans a week either side of the visible month.
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun goToNextMonth() = showMonth(_uiState.value.currentMonth.plusMonths(1))

    fun goToPreviousMonth() = showMonth(_uiState.value.currentMonth.minusMonths(1))

    fun goToToday() {
        val todayMonth = YearMonth.now()
        val today = LocalDate.now()
        if (loadingMonth != null && loadingMonth != todayMonth) {
            loadJob?.cancel()
            loadingMonth = null
            _uiState.update { it.copy(isLoading = false) }
        }
        _uiState.update { it.copy(currentMonth = todayMonth, selectedDate = today) }
        if (loadedMonth != todayMonth && loadingMonth != todayMonth) {
            load(forceRefresh = false)
        }
    }

    fun toggleFilter(filter: ReleaseRadarFilter) {
        if (_uiState.value.selection.toggled(filter) == null) return
        val enable = filter !in _uiState.value.selection.enabledFilters
        viewModelScope.launch {
            releaseRadarRepository.setFilterEnabled(filter, enable)
            widgetUpdater.requestRefresh()
        }
    }

    private fun showMonth(month: YearMonth) {
        _uiState.update { it.copy(currentMonth = month) }
        load(forceRefresh = false)
    }

    private fun load(forceRefresh: Boolean) {
        val key = settingsKey ?: return
        if (!key.radarr && !key.sonarr) return
        loadJob?.cancel()
        val month = _uiState.value.currentMonth
        loadingMonth = month
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val start = month.atDay(1).minusDays(7).format(DateTimeFormatter.ISO_LOCAL_DATE)
                val end = month.atEndOfMonth().plusDays(8).format(DateTimeFormatter.ISO_LOCAL_DATE)

                val (movieResult, seriesResult, calendarResult) = coroutineScope {
                    val movies = async { if (key.radarr) radarrRepository.getMovies(forceRefresh) else null }
                    val series = async { if (key.sonarr) sonarrRepository.getSeries(forceRefresh) else null }
                    val calendar = async { if (key.sonarr) sonarrRepository.getCalendarEpisodes(start, end) else null }
                    Triple(movies.await(), series.await(), calendar.await())
                }
                val movies = movieResult?.data.orEmpty()
                val series = seriesResult?.data.orEmpty()
                val calendar = calendarResult?.data
                val error = listOfNotNull(movieResult?.message, seriesResult?.message ?: calendarResult?.message)
                    .joinToString("\n").ifBlank { null }

                val selectionSnapshot = _uiState.value.selection
                val (sortedEvents, grouped) = withContext(Dispatchers.Default) {
                    val tvEvents = calendar?.let { ReleaseRadar.eventsFromCalendar(it, series) }
                        ?: ReleaseRadar.eventsFromNextAiring(series)
                    val sorted = (ReleaseRadar.eventsFromMovies(movies) + tvEvents).sortedBy { e -> e.date }
                    sorted to buildEventsByDate(sorted, selectionSnapshot)
                }

                loadedMonth = month.takeIf { error == null }
                _uiState.update { state ->
                    val resolvedGrouped = if (state.selection == selectionSnapshot) {
                        grouped
                    } else {
                        buildEventsByDate(sortedEvents, state.selection)
                    }
                    state.copy(
                        isLoading = false,
                        error = error,
                        offlineMovies = if (movieResult is Resource.Error && movieResult.isOffline) movies else emptyList(),
                        offlineShows = if (seriesResult is Resource.Error && seriesResult.isOffline) series else emptyList(),
                        events = sortedEvents,
                        eventsByDate = resolvedGrouped
                    )
                }
                if (forceRefresh) widgetUpdater.requestRefresh()
            } finally {
                if (loadingMonth == month) {
                    loadingMonth = null
                }
            }
        }
    }
}
