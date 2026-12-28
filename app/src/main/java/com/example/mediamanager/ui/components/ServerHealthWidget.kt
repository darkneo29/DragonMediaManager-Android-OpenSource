package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.StorageWarningLevel
import com.example.mediamanager.ui.screens.server.ServerHealthSummary
import com.example.mediamanager.ui.screens.server.ServerHealthViewModel
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

/**
 * Home-screen server health card (iOS `ServerHealthWidget`). Self-contained: obtains a
 * [ServerHealthViewModel], refreshes every 30 s while visible, and renders nothing when Unraid is
 * not configured, before the first load, or while the server is unreachable.
 *
 * @param onTap Opens the Server screen (also used by "View All" when [showHeader] is true)
 * @param showHeader Shows a "Server Health" title with a "View All" action above the card
 */
@Composable
fun ServerHealthWidget(
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = false,
    viewModel: ServerHealthViewModel = hiltViewModel()
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onVisible()
        onStopOrDispose { viewModel.onHidden() }
    }
    ServerHealthWidget(
        summary = summary,
        onTap = onTap,
        onRetry = viewModel::retry,
        modifier = modifier,
        showHeader = showHeader
    )
}

/** Stateless variant for previews/tests or callers that own the [ServerHealthSummary]. */
@Composable
fun ServerHealthWidget(
    summary: ServerHealthSummary,
    onTap: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = false
) {
    if (!summary.isVisible) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (showHeader) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Server Health", style = AppTypography.Title2, color = TextPrimary, modifier = Modifier.weight(1f))
                Text(
                    "View All",
                    style = AppTypography.Caption,
                    color = Secondary,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onTap)
                )
            }
        }
        GradientBorderCard(
            cornerRadius = 16.dp,
            borderStartAlpha = 0.3f,
            borderEndAlpha = 0.1f,
            onClick = { if (summary.hasError) onRetry() else onTap() }
        ) {
            WidgetContent(summary)
        }
    }
}

@Composable
private fun WidgetContent(summary: ServerHealthSummary) {
    val caption2 = AppTypography.Caption.copy(fontSize = 11.sp)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (summary.hasError) Icons.Default.Warning else Icons.Default.Dns,
                contentDescription = null,
                tint = if (summary.hasError) Error else Primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(Spacing.xs))
            Box(Modifier.weight(1f)) {
                when {
                    summary.isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = TextMuted
                    )
                    summary.hasError -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Server unavailable",
                            style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        Text("Tap to retry", style = caption2, color = Error)
                    }
                    summary.hostname != null -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            summary.hostname.uppercase(),
                            style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        val online = summary.storageCurrent && summary.arrayState?.isOnline == true
                        val stateColor = if (online) Success else Warning
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(6.dp).background(stateColor, CircleShape))
                            val label = if (summary.arrayState != null && !summary.storageCurrent) "Last known array" else "Array"
                            Text("$label: ${summary.arrayState?.displayName ?: "Unknown"}", style = caption2, color = stateColor)
                        }
                    }
                }
            }
            Icon(
                if (summary.hasError) Icons.Default.Refresh else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = if (summary.hasError) "Retry" else "Open server",
                tint = TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        summary.sectionErrors.forEach { message -> Text(message, style = caption2, color = Warning) }

        val capacity = summary.capacity
        if (capacity != null && capacity.isUsable) {
            val fraction = (capacity.usagePercentage / 100).toFloat().coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Surface)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(usageColor(capacity.usagePercentage))
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${capacity.formattedUsed} / ${capacity.formattedTotal}",
                    style = caption2,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Text(containersText(summary), style = caption2, color = TextMuted)
            }
            summary.warningLevel?.let { level ->
                val color = if (level == StorageWarningLevel.CRITICAL) Error else Warning
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
                    Text(
                        "${if (level == StorageWarningLevel.CRITICAL) "Array space critically low" else "Array space low"}: " +
                            "${capacity.formattedFree} free",
                        style = caption2.copy(fontWeight = FontWeight.SemiBold),
                        color = color
                    )
                }
            }
        } else if (summary.containersKnown) {
            Text(containersText(summary), style = caption2, color = TextMuted)
        }
    }
}

private fun containersText(summary: ServerHealthSummary): String =
    if (summary.containersKnown) "${summary.runningContainers}/${summary.totalContainers} containers" else "Containers unavailable"

private fun usageColor(percentage: Double): Color = when {
    percentage < 70 -> Secondary
    percentage < 85 -> Warning
    else -> Error
}
