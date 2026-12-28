package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.foundation.lazy.ScalingLazyListAnchorType
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dashboard.WearDashboardSnapshot
import com.example.mediamanager.wear.ui.theme.WearPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class UpcomingViewModel @Inject constructor(
    private val dashboardRepository: WearDashboardRepository
) : ViewModel() {
    val snapshot: StateFlow<WearDashboardSnapshot> = dashboardRepository.snapshot
    val isRefreshing: StateFlow<Boolean> = dashboardRepository.isRefreshing

    fun refreshIfStale() {
        viewModelScope.launch { dashboardRepository.refreshIfStale(STALE_AFTER_MS) }
    }

    fun refresh() {
        viewModelScope.launch { dashboardRepository.refresh() }
    }

    private companion object {
        const val STALE_AFTER_MS = 5 * 60 * 1000L
    }
}

@Composable
fun UpcomingScreen(viewModel: UpcomingViewModel = hiltViewModel()) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    LaunchedEffect(Unit) { viewModel.refreshIfStale() }

    WearListScreen(
        modifier = Modifier.fillMaxSize(),
        anchorType = ScalingLazyListAnchorType.ItemStart
    ) {
        item { ListHeader { Text("Upcoming") } }

        snapshot.upcomingError?.let { error ->
            item {
                Text(
                    text = error,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.Warning,
                    textAlign = TextAlign.Center
                )
            }
        }

        when {
            snapshot.generatedAtMillis == null -> item {
                Text(
                    text = if (isRefreshing) "Loading..." else "Not loaded yet",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
            snapshot.upcoming.isEmpty() -> item {
                EmptyStateCard(
                    title = "No upcoming releases",
                    subtitle = "Nothing from Radarr or Sonarr in the next 14 days."
                )
            }
            else -> snapshot.upcoming.forEachIndexed { index, upcoming ->
                item(key = "upcoming-$index-${upcoming.id}") { UpcomingRow(upcoming, today) }
            }
        }

        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::refresh,
                enabled = !isRefreshing,
                label = { Text(if (isRefreshing) "Refreshing..." else "Refresh") },
                icon = { Icon(imageVector = Icons.Default.Refresh, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}
