package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.repository.WearBazarrRepository
import com.example.mediamanager.wear.data.repository.WearBazarrWantedCounts
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.util.WearResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubtitleStatusUiState(
    val isLoading: Boolean = true,
    val isConfigured: Boolean = false,
    val counts: WearBazarrWantedCounts? = null,
    val error: String? = null
)

@HiltViewModel
class SubtitleStatusViewModel @Inject constructor(
    private val settingsRepository: WearSettingsRepository,
    private val bazarrRepository: WearBazarrRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(SubtitleStatusUiState())
    val uiState: StateFlow<SubtitleStatusUiState> = _uiState
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            if (!settings.isBazarrConfigured) {
                _uiState.update {
                    SubtitleStatusUiState(isLoading = false, isConfigured = false)
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, isConfigured = true, error = null) }
            when (val result = bazarrRepository.getWantedCounts()) {
                is WearResource.Success -> {
                    _uiState.update {
                        SubtitleStatusUiState(
                            isLoading = false,
                            isConfigured = true,
                            counts = result.data
                        )
                    }
                }
                is WearResource.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, isConfigured = true, error = result.message)
                    }
                }
                is WearResource.Loading -> Unit
            }
        }
    }
}

@Composable
fun SubtitleStatusScreen(
    onNavigateHome: () -> Unit,
    viewModel: SubtitleStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        uiState.isLoading -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Checking subtitles...",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.body2
                )
            }
        }
        !uiState.isConfigured -> {
            SubtitleStatusList(
                title = "Subtitles",
                body = "Configure Bazarr on your phone to see subtitle gaps here.",
                onRetry = viewModel::refresh,
                onNavigateHome = onNavigateHome
            )
        }
        uiState.error != null -> {
            SubtitleStatusList(
                title = "Subtitles",
                body = uiState.error ?: "Unable to load subtitle status.",
                onRetry = viewModel::refresh,
                onNavigateHome = onNavigateHome
            )
        }
        else -> {
            val counts = uiState.counts
            SubtitleStatusList(
                title = "Subtitles",
                body = when (counts?.total ?: 0) {
                    0 -> "No missing subtitles"
                    else -> "${counts?.total ?: 0} missing"
                },
                episodeText = "${counts?.episodes ?: 0} episodes",
                movieText = "${counts?.movies ?: 0} movies",
                onRetry = viewModel::refresh,
                onNavigateHome = onNavigateHome
            )
        }
    }
}

@Composable
private fun SubtitleStatusList(
    title: String,
    body: String,
    episodeText: String? = null,
    movieText: String? = null,
    onRetry: () -> Unit,
    onNavigateHome: () -> Unit
) {
    WearListScreen(
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            ListHeader {
                Text(title, textAlign = TextAlign.Center)
            }
        }
        item {
            Text(
                text = body,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.body1
            )
        }
        episodeText?.let {
            item {
                Text(text = it, textAlign = TextAlign.Center, style = MaterialTheme.typography.body2)
            }
        }
        movieText?.let {
            item {
                Text(text = it, textAlign = TextAlign.Center, style = MaterialTheme.typography.body2)
            }
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onRetry,
                label = { Text("Refresh") },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null
                    )
                },
                colors = ChipDefaults.primaryChipColors()
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateHome,
                label = { Text("Home") },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null
                    )
                },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}
