package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.screens.downloads.DownloadsSummaryItem
import com.example.mediamanager.ui.screens.downloads.DownloadsSummaryState
import com.example.mediamanager.ui.screens.downloads.DownloadsSummaryViewModel
import com.example.mediamanager.ui.screens.downloads.rememberScreenVisibility
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary

/**
 * Home-screen downloads overview (iOS `DashboardDownloadsWidget`). Renders nothing when
 * SABnzbd is not configured; a collapsed "Downloads · Idle ›" row while the queue is empty;
 * otherwise a "Downloads" header with "View All" and up to four queue items (or "Queue Paused").
 * Polls every 5 seconds while the hosting destination is started and the app is in the foreground.
 *
 * @param onOpen Navigate to the Downloads screen
 */
@Composable
fun DashboardDownloadsWidget(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DownloadsSummaryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val active = rememberScreenVisibility().isActive
    DisposableEffect(viewModel, active) {
        viewModel.setActive(active)
        onDispose { viewModel.setActive(false) }
    }
    DashboardDownloadsWidgetContent(state = state, onOpen = onOpen, modifier = modifier)
}

/** Stateless rendering of [DownloadsSummaryState] (previews/tests). */
@Composable
fun DashboardDownloadsWidgetContent(
    state: DownloadsSummaryState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        DownloadsSummaryState.Hidden -> Unit
        DownloadsSummaryState.Idle -> IdleRow(onOpen, modifier)
        else -> Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Downloads", style = AppTypography.Title2.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onOpen) { Text("View All", color = Secondary) }
            }
            when (state) {
                DownloadsSummaryState.Loading -> CircularProgressIndicator(color = Secondary, modifier = Modifier.size(24.dp))
                is DownloadsSummaryState.Unavailable -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Icon(Icons.Filled.WifiOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Text(state.message, style = AppTypography.Caption, color = TextSecondary)
                }
                is DownloadsSummaryState.Active -> ProgressSummary(state)
                else -> Unit
            }
        }
    }
}

@Composable
private fun IdleRow(onOpen: () -> Unit, modifier: Modifier) {
    GradientBorderCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Downloads, idle. Opens the download queue" },
        cornerRadius = Radius.md,
        onClick = onOpen
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Icon(Icons.Outlined.ArrowCircleDown, contentDescription = null, tint = Secondary, modifier = Modifier.size(24.dp))
            Text("Downloads", style = AppTypography.Headline, color = TextPrimary)
            Text("Idle", style = AppTypography.Subheadline, color = TextSecondary)
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
        }
    }
}

/** iOS `DownloadProgressSummary`. */
@Composable
private fun ProgressSummary(state: DownloadsSummaryState.Active) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Filled.ArrowCircleDown, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
            Text(
                if (state.isPaused) "Queue Paused" else "Download Progress",
                style = AppTypography.Headline,
                color = TextPrimary
            )
        }
        if (state.items.isEmpty()) {
            Text("No active downloads", style = AppTypography.Subheadline, color = TextSecondary)
        }
        state.items.forEach { SummaryRow(it) }
    }
}

@Composable
private fun SummaryRow(item: DownloadsSummaryItem) {
    GradientBorderCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        cornerRadius = Radius.md
    ) {
        Text(item.name, style = AppTypography.Headline, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(Spacing.xs))
        Row {
            Text(item.status, style = AppTypography.Caption, color = TextSecondary)
            Spacer(Modifier.weight(1f))
            Text("${item.percent}%", style = AppTypography.Caption, color = TextSecondary)
        }
        Spacer(Modifier.height(Spacing.xs))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Surface)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(item.progress)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Secondary)
            )
        }
        if (item.timeLeft.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(item.timeLeft, style = AppTypography.Caption, color = TextMuted)
        }
    }
}

