package com.example.mediamanager.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SabWarningsUiState(
    val isConfigured: Boolean = false,
    val warnings: List<SabWarning> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val error: String? = null,
    val isClearing: Boolean = false,
    /** One-shot feedback after Clear All ("Warnings cleared successfully." or an error). */
    val message: String? = null,
    val messageIsError: Boolean = false
)

/** Backs the SABnzbd "View Warnings" sheet (Downloads overflow menu) and the `sab_warnings` route. */
@HiltViewModel
class SabWarningsViewModel @Inject constructor(
    private val sabnzbdRepository: SabnzbdRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SabWarningsUiState())
    val uiState: StateFlow<SabWarningsUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .distinctUntilChangedBy { it.sabnzbdUrl to it.sabnzbdApiKey }
                .collect { settings ->
                    loadJob?.cancel()
                    _uiState.value = SabWarningsUiState(isConfigured = settings.isSabnzbdConfigured)
                }
        }
    }

    /** Fetches warnings (also used by Retry and the refresh button). */
    fun load() {
        if (!_uiState.value.isConfigured) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = sabnzbdRepository.getWarnings()) {
                is Resource.Success -> _uiState.update {
                    it.copy(warnings = result.data.orEmpty(), isLoading = false, hasLoaded = true)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(error = "Failed to fetch warnings: ${result.message}", isLoading = false, hasLoaded = true)
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearAll() {
        if (!_uiState.value.isConfigured || _uiState.value.isClearing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true) }
            when (val result = sabnzbdRepository.clearWarnings()) {
                is Resource.Success -> _uiState.update {
                    it.copy(isClearing = false, warnings = emptyList(),
                        message = "Warnings cleared successfully.", messageIsError = false)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isClearing = false, message = "Failed to clear warnings: ${result.message}", messageIsError = true)
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null, messageIsError = false) }
    }
}
