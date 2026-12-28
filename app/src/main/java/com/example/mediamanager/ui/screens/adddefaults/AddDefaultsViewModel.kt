package com.example.mediamanager.ui.screens.adddefaults

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.ui.addmedia.AddBehaviorPreset
import com.example.mediamanager.ui.addmedia.AddOptionsState
import com.example.mediamanager.ui.addmedia.MovieAddOptions
import com.example.mediamanager.ui.addmedia.MovieAddOptionsController
import com.example.mediamanager.ui.addmedia.SeriesAddOptions
import com.example.mediamanager.ui.addmedia.SeriesAddOptionsController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddDefaultsUiState(
    val isRadarrConfigured: Boolean = false,
    val isSonarrConfigured: Boolean = false,
    val isConfigLoaded: Boolean = false,
    val isSaving: Boolean = false,
    /** "Saved add defaults" or an error. */
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
)

@HiltViewModel
class AddDefaultsViewModel @Inject constructor(
    radarrRepository: RadarrRepository,
    sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddDefaultsUiState())
    val uiState: StateFlow<AddDefaultsUiState> = _uiState.asStateFlow()

    private val movieController = MovieAddOptionsController(radarrRepository, settingsRepository, viewModelScope)
    private val seriesController = SeriesAddOptionsController(sonarrRepository, settingsRepository, viewModelScope)
    val movieOptions: StateFlow<AddOptionsState<MovieAddOptions>> = movieController.state
    val seriesOptions: StateFlow<AddOptionsState<SeriesAddOptions>> = seriesController.state

    init {
        viewModelScope.launch {
            val settings = settingsRepository.getCurrentSettings()
            _uiState.update {
                it.copy(
                    isRadarrConfigured = settings.isRadarrConfigured,
                    isSonarrConfigured = settings.isSonarrConfigured,
                    isConfigLoaded = true
                )
            }
            if (settings.isRadarrConfigured) movieController.load()
            if (settings.isSonarrConfigured) seriesController.load()
        }
    }

    fun updateMovie(transform: (MovieAddOptions) -> MovieAddOptions) {
        movieController.update(transform)
        clearStatus()
    }

    fun updateSeries(transform: (SeriesAddOptions) -> SeriesAddOptions) {
        seriesController.update(transform)
        clearStatus()
    }

    fun applyMoviePreset(preset: AddBehaviorPreset) = updateMovie { it.applyPreset(preset) }

    fun applySeriesPreset(preset: AddBehaviorPreset) = updateSeries { it.applyPreset(preset) }

    fun applySeriesFutureEpisodesPreset() = updateSeries { it.applyFutureEpisodesPreset() }

    fun retryMovie() = movieController.retry()

    fun retrySeries() = seriesController.retry()

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val canSaveMovie = state.isRadarrConfigured && movieOptions.value.canAdd
        val canSaveSeries = state.isSonarrConfigured && seriesOptions.value.canAdd
        if (!canSaveMovie && !canSaveSeries) {
            _uiState.update {
                it.copy(
                    statusMessage = "Load valid quality profiles and root folders before saving.",
                    statusIsError = true
                )
            }
            return
        }
        _uiState.update { it.copy(isSaving = true, statusMessage = null) }
        viewModelScope.launch {
            try {
                if (canSaveMovie) {
                    settingsRepository.updateMovieAddDefaults(movieOptions.value.options.toDefaults())
                }
                if (canSaveSeries) {
                    settingsRepository.updateSeriesAddDefaults(seriesOptions.value.options.toDefaults())
                }
                val skipped = (state.isRadarrConfigured && !canSaveMovie) ||
                    (state.isSonarrConfigured && !canSaveSeries)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        statusMessage = if (skipped) {
                            "Saved loaded defaults; skipped unavailable service."
                        } else {
                            "Saved add defaults"
                        },
                        statusIsError = skipped
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, statusMessage = "Could not save defaults: ${e.message}", statusIsError = true)
                }
            }
        }
    }

    private fun clearStatus() {
        if (_uiState.value.statusMessage != null) _uiState.update { it.copy(statusMessage = null) }
    }
}
