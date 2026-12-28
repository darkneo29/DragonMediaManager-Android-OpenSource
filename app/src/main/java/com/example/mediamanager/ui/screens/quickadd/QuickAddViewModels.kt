package com.example.mediamanager.ui.screens.quickadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.ui.addmedia.AddBehaviorPreset
import com.example.mediamanager.ui.addmedia.AddOptionsFailure
import com.example.mediamanager.ui.addmedia.AddOptionsState
import com.example.mediamanager.ui.addmedia.MovieAddOptions
import com.example.mediamanager.ui.addmedia.MovieAddOptionsController
import com.example.mediamanager.ui.addmedia.SeriesAddOptions
import com.example.mediamanager.ui.addmedia.SeriesAddOptionsController
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Lightweight display info for the Quick Add header (poster, year, overview, rating). */
data class QuickAddInfo(
    val title: String = "",
    val year: Int? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val voteAverage: Double? = null
)

data class QuickAddUiState(
    val tmdbId: Int? = null,
    val tvdbId: Int? = null,
    val info: QuickAddInfo = QuickAddInfo(),
    val trailerUrl: String? = null,
    val isLoadingTrailer: Boolean = false,
    val isAdding: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
    /** Library id of the added item; set once on success and cleared by consumeAdded(). */
    val addedLibraryId: Int? = null
)

@HiltViewModel
class QuickAddMovieViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val tmdbRepository: TmdbRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(QuickAddUiState())
    val uiState: StateFlow<QuickAddUiState> = _uiState.asStateFlow()

    private val optionsController = MovieAddOptionsController(radarrRepository, settingsRepository, viewModelScope)
    val optionsState: StateFlow<AddOptionsState<MovieAddOptions>> = optionsController.state

    private var tmdbId: Int? = null
    private var jobs = mutableListOf<Job>()

    /** Prepares the sheet for [tmdbId]; re-entering with the same id keeps in-progress edits. */
    fun start(tmdbId: Int, info: QuickAddInfo?) {
        if (this.tmdbId == tmdbId && !_uiState.value.isSuccess) return
        this.tmdbId = tmdbId
        jobs.forEach { it.cancel() }
        jobs.clear()
        _uiState.value = QuickAddUiState(
            tmdbId = tmdbId,
            info = info ?: QuickAddInfo(),
            isLoadingTrailer = true
        )
        optionsController.load()
        jobs += viewModelScope.launch {
            val url = (tmdbRepository.getMovieTrailerUrl(tmdbId) as? Resource.Success)?.data
            _uiState.update { it.copy(trailerUrl = url, isLoadingTrailer = false) }
        }
        if (info == null || info.posterUrl == null || info.overview.isNullOrBlank()) {
            jobs += viewModelScope.launch {
                val movie = (radarrRepository.searchMovies("tmdb:$tmdbId") as? Resource.Success)
                    ?.data?.firstOrNull { it.tmdbId == tmdbId } ?: return@launch
                _uiState.update { state ->
                    val current = state.info
                    state.copy(
                        info = current.copy(
                            title = current.title.ifBlank { movie.title },
                            year = current.year ?: movie.year.takeIf { it > 0 },
                            overview = current.overview?.takeIf { it.isNotBlank() } ?: movie.overview,
                            posterUrl = current.posterUrl ?: movie.posterUrl
                        )
                    )
                }
            }
        }
    }

    fun updateOptions(transform: (MovieAddOptions) -> MovieAddOptions) = optionsController.update(transform)

    fun applyPreset(preset: AddBehaviorPreset) = optionsController.applyPreset(preset)

    fun retryOptions() = optionsController.retry()

    fun consumeAdded() {
        _uiState.update { it.copy(addedLibraryId = null) }
    }

    fun add() {
        val id = tmdbId ?: return
        val state = _uiState.value
        if (state.isAdding || state.isSuccess) return
        val options = optionsState.value
        val profileId = options.options.qualityProfileId
        if (!options.canAdd || profileId == null) {
            _uiState.update { it.copy(errorMessage = "Load a quality profile and root folder before adding this movie.") }
            return
        }
        _uiState.update { it.copy(isAdding = true, errorMessage = null) }
        jobs += viewModelScope.launch {
            optionsController.persist()
            // Identifier lookup so remakes / localized titles cannot resolve to the wrong movie.
            val lookup = radarrRepository.searchMovies("tmdb:$id")
            if (lookup is Resource.Error) {
                fail(AddOptionsFailure.addFailureMessage(lookup.message, "Radarr", "movie"))
                return@launch
            }
            val movie = lookup.data?.firstOrNull { it.tmdbId == id }
            if (movie == null) {
                fail("The exact TMDB movie could not be found in Radarr.")
                return@launch
            }
            if (movie.id > 0) {
                fail("Movie already in library")
                return@launch
            }
            val selected = options.options
            when (val result = radarrRepository.addMovie(
                title = movie.title,
                tmdbId = movie.tmdbId,
                qualityProfileId = profileId,
                rootFolderPath = selected.rootFolderPath.ifBlank { "/movies/" },
                monitorMode = selected.monitorMode,
                minimumAvailability = selected.minimumAvailability,
                searchForMovie = selected.searchForMovie,
                addMethod = "manual",
                tags = selected.tagIds.sorted()
            )) {
                is Resource.Success -> {
                    val addedId = result.data?.id?.takeIf { it > 0 }
                    if (addedId != null) {
                        _uiState.update {
                            it.copy(isAdding = false, isSuccess = true, addedLibraryId = addedId)
                        }
                    } else {
                        fail("Movie was added but Radarr did not return a valid library ID.")
                    }
                }
                else -> fail(AddOptionsFailure.addFailureMessage(result.message, "Radarr", "movie"))
            }
        }
    }

    private fun fail(message: String) {
        _uiState.update { it.copy(isAdding = false, errorMessage = message) }
    }
}

@HiltViewModel
class QuickAddSeriesViewModel @Inject constructor(
    private val sonarrRepository: SonarrRepository,
    private val tmdbRepository: TmdbRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(QuickAddUiState())
    val uiState: StateFlow<QuickAddUiState> = _uiState.asStateFlow()

    private val optionsController = SeriesAddOptionsController(sonarrRepository, settingsRepository, viewModelScope)
    val optionsState: StateFlow<AddOptionsState<SeriesAddOptions>> = optionsController.state

    private var key: Pair<Int?, Int?>? = null
    private var tmdbId: Int? = null
    private var knownTvdbId: Int? = null
    private var jobs = mutableListOf<Job>()

    /** Prepares the sheet. Pass a [tvdbId] when known; otherwise it is resolved from [tmdbId]. */
    fun start(tmdbId: Int?, tvdbId: Int?, info: QuickAddInfo?) {
        val newKey = tmdbId to tvdbId
        if (key == newKey && !_uiState.value.isSuccess) return
        key = newKey
        this.tmdbId = tmdbId
        knownTvdbId = tvdbId
        jobs.forEach { it.cancel() }
        jobs.clear()
        _uiState.value = QuickAddUiState(
            tmdbId = tmdbId,
            tvdbId = tvdbId,
            info = info ?: QuickAddInfo(),
            isLoadingTrailer = true
        )
        optionsController.load()
        jobs += viewModelScope.launch {
            val result = when {
                tmdbId != null -> tmdbRepository.getTVShowTrailerUrl(tmdbId)
                tvdbId != null -> tmdbRepository.getTVShowTrailerUrlByTvdbId(tvdbId)
                else -> null
            }
            _uiState.update { it.copy(trailerUrl = (result as? Resource.Success)?.data, isLoadingTrailer = false) }
        }
        if (info == null || info.posterUrl == null || info.overview.isNullOrBlank()) {
            jobs += viewModelScope.launch {
                val resolved = resolveTvdbId() ?: return@launch
                val series = (sonarrRepository.searchSeries("tvdb:$resolved") as? Resource.Success)
                    ?.data?.firstOrNull { it.tvdbId == resolved } ?: return@launch
                _uiState.update { state ->
                    val current = state.info
                    state.copy(
                        info = current.copy(
                            title = current.title.ifBlank { series.title },
                            year = current.year ?: series.year.takeIf { it > 0 },
                            overview = current.overview?.takeIf { it.isNotBlank() } ?: series.overview,
                            posterUrl = current.posterUrl ?: series.posterUrl
                        )
                    )
                }
            }
        }
    }

    private suspend fun resolveTvdbId(): Int? {
        knownTvdbId?.let { return it }
        val id = tmdbId ?: return null
        val resolved = (tmdbRepository.getTVShowExternalIds(id) as? Resource.Success)?.data
        knownTvdbId = resolved
        return resolved
    }

    fun updateOptions(transform: (SeriesAddOptions) -> SeriesAddOptions) = optionsController.update(transform)

    fun applyPreset(preset: AddBehaviorPreset) = optionsController.applyPreset(preset)

    fun applyFutureEpisodesPreset() = optionsController.applyFutureEpisodesPreset()

    fun retryOptions() = optionsController.retry()

    fun consumeAdded() {
        _uiState.update { it.copy(addedLibraryId = null) }
    }

    fun add() {
        val state = _uiState.value
        if (state.isAdding || state.isSuccess) return
        val options = optionsState.value
        val profileId = options.options.qualityProfileId
        if (!options.canAdd || profileId == null) {
            _uiState.update { it.copy(errorMessage = "Load a quality profile and root folder before adding this show.") }
            return
        }
        _uiState.update { it.copy(isAdding = true, errorMessage = null) }
        jobs += viewModelScope.launch {
            optionsController.persist()
            val tvdbId = resolveTvdbId()
            if (tvdbId == null) {
                fail("This show has no TVDB ID, so Sonarr cannot add it.")
                return@launch
            }
            val lookup = sonarrRepository.searchSeries("tvdb:$tvdbId")
            if (lookup is Resource.Error) {
                fail(AddOptionsFailure.addFailureMessage(lookup.message, "Sonarr", "show"))
                return@launch
            }
            val series = lookup.data?.firstOrNull { it.tvdbId == tvdbId }
            if (series == null) {
                fail("The exact show could not be found in Sonarr.")
                return@launch
            }
            if (series.id > 0) {
                fail("Show already in library")
                return@launch
            }
            val selected = options.options
            when (val result = sonarrRepository.addSeries(
                title = series.title,
                tvdbId = tvdbId,
                qualityProfileId = profileId,
                rootFolderPath = selected.rootFolderPath.ifBlank { "/tv/" },
                monitorMode = selected.monitorMode,
                searchForMissingEpisodes = selected.searchForMissingEpisodes,
                searchForCutoffUnmetEpisodes = selected.searchForCutoffUnmetEpisodes,
                seriesType = selected.seriesType,
                seasonFolder = selected.seasonFolder,
                monitorNewItems = selected.monitorNewItems,
                tags = selected.tagIds.sorted(),
                monitored = selected.monitored
            )) {
                is Resource.Success -> {
                    val addedId = result.data?.id?.takeIf { it > 0 }
                    if (addedId != null) {
                        _uiState.update {
                            it.copy(isAdding = false, isSuccess = true, addedLibraryId = addedId)
                        }
                    } else {
                        fail("Show was added but Sonarr did not return a valid library ID.")
                    }
                }
                else -> fail(AddOptionsFailure.addFailureMessage(result.message, "Sonarr", "show"))
            }
        }
    }

    private fun fail(message: String) {
        _uiState.update { it.copy(isAdding = false, errorMessage = message) }
    }
}
