package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dashboard.WearDashboardSnapshot
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.ui.theme.WearPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val settings: WearSettings = WearSettings(),
    val snapshot: WearDashboardSnapshot = WearDashboardSnapshot(),
    val isRefreshing: Boolean = false
) {
    val isConfigured: Boolean get() = settings.isConfigured
    val canFindAndAdd: Boolean get() = settings.isRadarrConfigured || settings.isSonarrConfigured
    val subtitleGapCount: Int? get() = snapshot.subtitleMissingCount.takeIf { settings.isBazarrConfigured }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsRepository: WearSettingsRepository,
    private val dashboardRepository: WearDashboardRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState
    private var lastSettings: WearSettings? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val isFirstEmission = lastSettings == null
                val settingsChanged = !isFirstEmission && lastSettings != settings
                lastSettings = settings

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        settings = settings
                    )
                }

                if (settings.isConfigured) {
                    if (isFirstEmission) refreshIfStale()
                    else if (settingsChanged) refresh(force = true)
                }
            }
        }
        viewModelScope.launch {
            combine(dashboardRepository.snapshot, dashboardRepository.isRefreshing) { snapshot, refreshing ->
                snapshot to refreshing
            }.collect { (snapshot, refreshing) ->
                _uiState.update { it.copy(snapshot = snapshot, isRefreshing = refreshing) }
            }
        }
    }

    /** Called whenever the screen becomes visible. */
    fun refreshIfStale() {
        if (!_uiState.value.isConfigured) return
        viewModelScope.launch { dashboardRepository.refreshIfStale(STALE_AFTER_MS) }
    }

    fun refresh(force: Boolean = true) {
        viewModelScope.launch { dashboardRepository.refresh(forceLibrary = force) }
    }

    private companion object {
        const val STALE_AFTER_MS = 60_000L
    }
}

/** Ticks every [intervalMillis] so relative labels such as "Updated 3m ago" stay current. */
@Composable
internal fun rememberNowMillis(intervalMillis: Long = 30_000L): State<Long> =
    produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(intervalMillis)
            value = System.currentTimeMillis()
        }
    }

@Composable
fun HomeScreen(
    onNavigateToSummary: () -> Unit,
    onNavigateToFind: () -> Unit,
    onNavigateToDownloads: () -> Unit,
    onNavigateToUpcoming: () -> Unit,
    onNavigateToSubtitleStatus: () -> Unit,
    onNavigateToNotConfigured: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val now by rememberNowMillis()

    LaunchedEffect(uiState.isLoading, uiState.isConfigured) {
        if (!uiState.isLoading && !uiState.isConfigured) {
            onNavigateToNotConfigured()
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshIfStale()
        }
    }

    if (uiState.isLoading) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val snapshot = uiState.snapshot
    val settings = uiState.settings
    val hasSnapshot = snapshot.generatedAtMillis != null

    WearListScreen(modifier = Modifier.fillMaxSize()) {
        item {
            ListHeader {
                Text(text = "Media", textAlign = TextAlign.Center)
            }
        }
        if (uiState.canFindAndAdd) item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToFind,
                label = { Text("Find & Add") },
                secondaryLabel = { Text("Voice or type a title") },
                icon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                colors = ChipDefaults.primaryChipColors()
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToSummary,
                label = { Text("Summary") },
                secondaryLabel = { Text("Latest status") },
                icon = { Icon(imageVector = Icons.Default.Summarize, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
        if (settings.isSabnzbdConfigured) item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToDownloads,
                label = { Text("Downloads") },
                secondaryLabel = {
                    Text(
                        if (!hasSnapshot && settings.isSabnzbdConfigured) "Loading..."
                        else snapshot.downloads.statusText,
                        maxLines = 1
                    )
                },
                icon = { Icon(imageVector = Icons.Default.Download, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
        if (uiState.canFindAndAdd) item {
            val next = snapshot.upcoming.firstOrNull()
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToUpcoming,
                label = { Text("Upcoming") },
                secondaryLabel = {
                    Text(
                        when {
                            !hasSnapshot -> "Loading..."
                            snapshot.upcomingError != null && next == null -> "Calendar unavailable"
                            next != null -> "${WearDashboardMapper.relativeDateText(next.date, LocalDate.now())}: ${next.title}"
                            else -> "Nothing in 14 days"
                        },
                        maxLines = 1
                    )
                },
                icon = { Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
        if (settings.isBazarrConfigured) item {
            val count = uiState.subtitleGapCount
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToSubtitleStatus,
                label = { Text("Subtitles") },
                secondaryLabel = {
                    Text(
                        when (count) {
                            null -> "Check status"
                            0 -> "All caught up"
                            else -> "$count missing"
                        }
                    )
                },
                icon = { Icon(imageVector = Icons.Default.Subtitles, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }

        if (uiState.canFindAndAdd) item { ListHeader { Text("Library") } }
        if (uiState.canFindAndAdd) item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (settings.isRadarrConfigured) MetricTile(
                    value = snapshot.movieCount?.toString() ?: "—",
                    label = "Movies",
                    icon = Icons.Default.Movie,
                    modifier = Modifier.weight(1f)
                )
                if (settings.isSonarrConfigured) MetricTile(
                    value = snapshot.showCount?.toString() ?: "—",
                    label = "Shows",
                    icon = Icons.Default.Tv,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { ListHeader { Text("Services") } }
        val services = snapshot.services.ifEmpty {
            WearDashboardMapper.serviceSummaries(settings, null, null, null, null)
        }
        services.forEach { service ->
            item(key = "service-${service.id}") { ServiceRow(service) }
        }

        item {
            Text(
                text = if (uiState.isRefreshing) "Refreshing..."
                else "Updated ${WearDashboardMapper.relativeSyncText(snapshot.generatedAtMillis, now)}",
                style = MaterialTheme.typography.caption2,
                color = WearPalette.SecondaryText,
                textAlign = TextAlign.Center
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.refresh(force = true) },
                enabled = !uiState.isRefreshing,
                label = { Text(if (uiState.isRefreshing) "Refreshing..." else "Refresh") },
                icon = { Icon(imageVector = Icons.Default.Refresh, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}
