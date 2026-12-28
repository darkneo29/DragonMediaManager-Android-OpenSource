package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.foundation.lazy.ScalingLazyListAnchorType
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dashboard.WearDownloadsSummary
import com.example.mediamanager.wear.ui.theme.WearPalette
import com.example.mediamanager.wear.util.WearResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadsUiState(
    val downloads: WearDownloadsSummary = WearDownloadsSummary.NotConfigured,
    val hasLoaded: Boolean = false,
    val isControlling: Boolean = false,
    val actionMessage: String? = null
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val dashboardRepository: WearDashboardRepository
) : ViewModel() {
    private val isControlling = MutableStateFlow(false)
    private val actionMessage = MutableStateFlow<String?>(null)
    private val hasPolled = MutableStateFlow(false)

    val uiState: StateFlow<DownloadsUiState> = combine(
        dashboardRepository.snapshot,
        isControlling,
        actionMessage,
        hasPolled
    ) { snapshot, controlling, message, polled ->
        DownloadsUiState(
            downloads = snapshot.downloads,
            hasLoaded = polled || snapshot.generatedAtMillis != null,
            isControlling = controlling,
            actionMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    suspend fun refresh() {
        dashboardRepository.refreshDownloads()
        hasPolled.value = true
    }

    fun refreshNow() {
        viewModelScope.launch { dashboardRepository.refreshDownloads() }
    }

    fun toggleQueue() {
        if (isControlling.value) return
        val pause = !uiState.value.downloads.isPaused
        isControlling.value = true
        actionMessage.value = null
        viewModelScope.launch {
            try {
                val result = dashboardRepository.setQueuePaused(pause)
                actionMessage.value = when (result) {
                    is WearResource.Success -> if (pause) "Queue paused" else "Queue resumed"
                    is WearResource.Error -> result.message
                    is WearResource.Loading -> null
                }
            } finally {
                isControlling.value = false
            }
        }
    }
}

@Composable
fun DownloadsScreen(viewModel: DownloadsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val downloads = uiState.downloads

    // Poll every 10 s while the screen is visible (mirrors the iOS watch Downloads view).
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refresh()
                delay(DOWNLOADS_POLL_INTERVAL_MS)
            }
        }
    }

    WearListScreen(
        modifier = Modifier.fillMaxSize(),
        anchorType = ScalingLazyListAnchorType.ItemStart
    ) {
        item { ListHeader { Text("Downloads") } }

        if (!uiState.hasLoaded) {
            item {
                Text(
                    text = "Loading...",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
            return@WearListScreen
        }

        if (!downloads.isConfigured) {
            item {
                EmptyStateCard(
                    title = "Set up SABnzbd",
                    subtitle = "Configure downloads in Media Manager on your phone."
                )
            }
            return@WearListScreen
        }

        item {
            Text(
                text = downloads.statusText,
                style = MaterialTheme.typography.title3,
                textAlign = TextAlign.Center,
                color = if (downloads.errorMessage != null) WearPalette.Warning else MaterialTheme.colors.onBackground
            )
        }
        item {
            Text(
                text = WearDashboardMapper.formatBytesPerSecond(downloads.speedBytesPerSecond),
                style = MaterialTheme.typography.caption1,
                color = WearPalette.SecondaryText,
                textAlign = TextAlign.Center
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::toggleQueue,
                enabled = !uiState.isControlling && downloads.errorMessage == null,
                label = {
                    Text(
                        when {
                            uiState.isControlling -> "Updating..."
                            downloads.isPaused -> "Resume queue"
                            else -> "Pause queue"
                        }
                    )
                },
                icon = {
                    Icon(
                        imageVector = if (downloads.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null
                    )
                },
                colors = ChipDefaults.primaryChipColors()
            )
        }
        uiState.actionMessage?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
        }

        item { ListHeader { Text("Queue") } }
        if (downloads.items.isEmpty() && downloads.errorMessage == null) {
            item {
                Text(
                    text = "No downloads queued",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
        }
        downloads.items.forEachIndexed { index, download ->
            item(key = "download-$index-${download.id}") { DownloadRow(download) }
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::refreshNow,
                label = { Text("Refresh") },
                icon = { Icon(imageVector = Icons.Default.Refresh, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}

private const val DOWNLOADS_POLL_INTERVAL_MS = 10_000L
