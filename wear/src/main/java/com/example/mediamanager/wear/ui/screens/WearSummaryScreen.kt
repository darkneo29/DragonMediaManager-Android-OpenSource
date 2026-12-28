package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import java.time.LocalDate

@Composable
internal fun WearSummaryScreen(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val now by rememberNowMillis()
    LaunchedEffect(Unit) { viewModel.refreshIfStale() }
    val lines = WearDashboardMapper.statusLines(state.snapshot, LocalDate.now())
    WearListScreen {
        item { ListHeader { Text("Summary") } }
        if (lines.isEmpty()) item {
            Text(if (state.isRefreshing) "Checking services…" else "No status available")
        }
        lines.forEachIndexed { index, line ->
            item {
                Text(
                    line, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    textAlign = TextAlign.Center,
                    style = if (index == 0) MaterialTheme.typography.title3 else MaterialTheme.typography.body2,
                    color = if (index == 0) MaterialTheme.colors.primary else MaterialTheme.colors.onBackground
                )
            }
        }
        if (state.snapshot.generatedAtMillis != null) item {
            Text(
                "Updated ${WearDashboardMapper.relativeSyncText(state.snapshot.generatedAtMillis, now)}",
                style = MaterialTheme.typography.caption2
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.refresh() },
                enabled = !state.isRefreshing && state.isConfigured,
                label = { Text(if (state.isRefreshing) "Refreshing…" else "Refresh") },
                icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}
