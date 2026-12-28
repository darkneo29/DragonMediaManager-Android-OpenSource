package com.example.mediamanager.ui.screens.tmdb

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.TmdbTVShowDetails
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TmdbTVShowDetailUiState(
    val isLoading: Boolean = false,
    val tvShow: TmdbTVShowDetails? = null,
    val error: String? = null,
    val trailerUrl: String? = null,
    val isLoadingTrailer: Boolean = false
)

@HiltViewModel
class TmdbTVShowDetailViewModel @Inject constructor(
    private val tmdbRepository: TmdbRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TmdbTVShowDetailUiState())
    val uiState: StateFlow<TmdbTVShowDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var trailerJob: Job? = null

    fun loadTVShow(tvShowId: Int) {
        loadJob?.cancel()
        trailerJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = TmdbTVShowDetailUiState(isLoading = true)
            when (val result = tmdbRepository.getTVShowDetails(tvShowId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false, tvShow = result.data) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                }
                is Resource.Loading -> {
                    _uiState.update { it.copy(isLoading = true) }
                }
            }
        }
    }

    fun fetchTrailerUrl(onResult: (String?) -> Unit) {
        val tmdbId = _uiState.value.tvShow?.id ?: return

        trailerJob?.cancel()
        trailerJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTrailer = true) }
            when (val result = tmdbRepository.getTVShowTrailerUrl(tmdbId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoadingTrailer = false, trailerUrl = result.data) }
                    onResult(result.data)
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoadingTrailer = false) }
                    onResult(null) // Fallback to search
                }
                is Resource.Loading -> {}
            }
        }
    }
}
