package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads Radarr profiles/folders/tags, pre-fills options from saved defaults and persists edits.
 * Owned by a ViewModel and driven on its scope.
 */
class MovieAddOptionsController(
    private val radarrRepository: RadarrRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(AddOptionsState(MovieAddOptions()))
    val state: StateFlow<AddOptionsState<MovieAddOptions>> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun load(forceRefresh: Boolean = false) {
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = scope.launch {
            val defaults = settingsRepository.getCurrentSettings().movieAddDefaults
            val result = loadAddOptions(
                server = "Radarr",
                forceRefresh = forceRefresh,
                profiles = { radarrRepository.getQualityProfiles(it) },
                folders = { radarrRepository.getRootFolders(it) },
                tags = { radarrRepository.getTags(it) }
            )
            _state.update {
                it.copy(
                    options = MovieAddOptions.fromDefaults(defaults, result.qualityProfiles, result.rootFolders, result.tags),
                    qualityProfiles = result.qualityProfiles,
                    rootFolders = result.rootFolders,
                    tags = result.tags.orEmpty(),
                    isLoading = false,
                    errorMessage = result.errorMessage,
                    tagsUnavailable = result.tagsUnavailable
                )
            }
        }
    }

    /** Retry bypasses (and replaces) cached profile/folder lists. */
    fun retry() = load(forceRefresh = true)

    fun update(transform: (MovieAddOptions) -> MovieAddOptions) {
        _state.update { it.copy(options = transform(it.options)) }
    }

    fun applyPreset(preset: AddBehaviorPreset) = update { it.applyPreset(preset) }

    /** Saves the current options as defaults (only once they are known-valid). */
    suspend fun persist() {
        val current = _state.value
        if (!current.canAdd) return
        try {
            settingsRepository.updateMovieAddDefaults(current.options.toDefaults())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Persisting defaults is best-effort.
        }
    }
}

/** Sonarr counterpart of [MovieAddOptionsController]. */
class SeriesAddOptionsController(
    private val sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(AddOptionsState(SeriesAddOptions()))
    val state: StateFlow<AddOptionsState<SeriesAddOptions>> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun load(forceRefresh: Boolean = false) {
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = scope.launch {
            val defaults = settingsRepository.getCurrentSettings().seriesAddDefaults
            val result = loadAddOptions(
                server = "Sonarr",
                forceRefresh = forceRefresh,
                profiles = { sonarrRepository.getQualityProfiles(it) },
                folders = { sonarrRepository.getRootFolders(it) },
                tags = { sonarrRepository.getTags(it) }
            )
            _state.update {
                it.copy(
                    options = SeriesAddOptions.fromDefaults(defaults, result.qualityProfiles, result.rootFolders, result.tags),
                    qualityProfiles = result.qualityProfiles,
                    rootFolders = result.rootFolders,
                    tags = result.tags.orEmpty(),
                    isLoading = false,
                    errorMessage = result.errorMessage,
                    tagsUnavailable = result.tagsUnavailable
                )
            }
        }
    }

    fun retry() = load(forceRefresh = true)

    fun update(transform: (SeriesAddOptions) -> SeriesAddOptions) {
        _state.update { it.copy(options = transform(it.options)) }
    }

    fun applyPreset(preset: AddBehaviorPreset) = update { it.applyPreset(preset) }

    fun applyFutureEpisodesPreset() = update { it.applyFutureEpisodesPreset() }

    suspend fun persist() {
        val current = _state.value
        if (!current.canAdd) return
        try {
            settingsRepository.updateSeriesAddDefaults(current.options.toDefaults())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Persisting defaults is best-effort.
        }
    }
}
