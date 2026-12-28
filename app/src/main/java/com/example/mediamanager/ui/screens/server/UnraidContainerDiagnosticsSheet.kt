package com.example.mediamanager.ui.screens.server

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.ui.components.MonospaceLogLine
import com.example.mediamanager.ui.components.UnraidSectionMessage
import com.example.mediamanager.ui.components.serverFocus
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardElevated
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.util.LocalIsTvDevice
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import java.math.RoundingMode
import java.text.NumberFormat

/** The stream is owned by the visible sheet, independent of the server's polling cycle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnraidContainerDiagnosticsSheet(
    container: UnraidDockerContainer,
    onDismiss: () -> Unit,
    viewModel: ContainerDiagnosticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel, container.id) {
        viewModel.start(container.id)
        onStopOrDispose { viewModel.stop() }
    }

    val window = LocalMediaWindowState.current
    if (window.widthDp >= 720 || window.posture != MediaWindowPosture.FLAT) {
        // A standard bottom sheet is too narrow for the independent log and metrics panes.
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Background).safeDrawingPadding()) {
                DiagnosticsToolbar(onDismiss, viewModel::refresh, state.isRefreshingLogs)
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryWeight = 0.4f,
                    supportingWeight = 0.6f,
                    primaryPane = { pane -> DiagnosticsList(pane) { metricItems(container, state) } },
                    supportingPane = { pane -> DiagnosticsList(pane) { logItems(state) } }
                )
            }
        }
    } else {
        AdaptiveModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Background,
            dragHandle = null
        ) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
                DiagnosticsToolbar(onDismiss, viewModel::refresh, state.isRefreshingLogs)
                DiagnosticsList(Modifier.fillMaxSize()) {
                    metricItems(container, state)
                    logItems(state)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsToolbar(onDone: () -> Unit, onRefresh: () -> Unit, refreshing: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val colors = ButtonDefaults.textButtonColors(containerColor = CardElevated, contentColor = TextPrimary)
        TextButton(onClick = onDone, modifier = Modifier.serverFocus(readOnly = false), colors = colors) { Text("Done", style = AppTypography.Body) }
        TextButton(onClick = onRefresh, enabled = !refreshing, modifier = Modifier.serverFocus(readOnly = false), colors = colors) {
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Secondary)
            }
            Text("Refresh", style = AppTypography.Body, modifier = Modifier.padding(horizontal = Spacing.xs))
        }
    }
}

@Composable
private fun DiagnosticsList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        content = content
    )
}

private fun LazyListScope.metricItems(container: UnraidDockerContainer, state: ContainerDiagnosticsUiState) {
    item("name") {
        Text(container.displayName, style = AppTypography.Title1.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
    }
    item("image") {
        Text(container.image, style = AppTypography.Caption, color = TextSecondary, modifier = Modifier.padding(top = Spacing.sm))
    }
    item("status") { Text(container.status, style = AppTypography.Body, color = TextPrimary) }
    val stats = state.stats
    if (stats != null) {
        item("stats") {
            Column(Modifier.fillMaxWidth().serverFocus().padding(if (LocalIsTvDevice.current) Spacing.sm else 0.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("CPU: ${diagnosticPercent(stats.cpuPercent)}", style = AppTypography.Body, color = TextPrimary)
                Text("Memory: ${stats.memUsage} (${diagnosticPercent(stats.memPercent)})", style = AppTypography.Body, color = TextPrimary)
                Text("Network I/O: ${stats.netIO}", style = AppTypography.Body, color = TextPrimary)
                Text("Block I/O: ${stats.blockIO}", style = AppTypography.Body, color = TextPrimary)
            }
        }
    } else if (state.statsError == null) {
        item("waiting") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Secondary)
                Text("Waiting for resource metrics…", style = AppTypography.Subheadline, color = TextSecondary)
            }
        }
    }
    if (state.statsError != null) {
        item("stats-error") { UnraidSectionMessage("Resource metrics", state.statsError, state.statsUpdatedAt) }
    }
}

internal fun diagnosticPercent(value: Double): String {
    if (!value.isFinite()) return "Unavailable"
    val format = NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = 1
        minimumFractionDigits = 1
        roundingMode = RoundingMode.HALF_EVEN
    }
    return "${format.format(value)}%"
}

private fun LazyListScope.logItems(state: ContainerDiagnosticsUiState) {
    item("logs-title") {
        Text("Recent logs", style = AppTypography.Headline, color = TextPrimary, modifier = Modifier.padding(top = Spacing.sm))
    }
    item("logs-hint") {
        Text("Most recent 200 lines. Refresh to retrieve new logs.", style = AppTypography.Caption, color = TextSecondary)
    }
    if (state.isRefreshingLogs && state.logs.value == null) {
        item("logs-loading") { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Secondary) }
    }
    if (state.logs.error != null) {
        item("logs-error") { UnraidSectionMessage("Logs", state.logs.error, state.logs.updatedAt) }
    }
    val lines = state.logs.value?.lines ?: return
    if (lines.isEmpty()) {
        item("logs-empty") { Text("No log lines returned.", style = AppTypography.Body, color = TextSecondary) }
    }
    itemsIndexed(
        items = lines.take(200),
        key = { index, _ -> "log-$index" },
        contentType = { _, _ -> "log_line" }
    ) { _, line -> MonospaceLogLine(line.timestamp, line.message, Modifier.fillMaxWidth().serverFocus().padding(if (LocalIsTvDevice.current) Spacing.xs else 0.dp)) }
}
