package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import com.example.mediamanager.wear.data.dashboard.WearDownloadItem
import com.example.mediamanager.wear.data.dashboard.WearServiceState
import com.example.mediamanager.wear.data.dashboard.WearServiceSummary
import com.example.mediamanager.wear.data.dashboard.WearUpcomingItem
import com.example.mediamanager.wear.ui.theme.WearPalette
import java.time.LocalDate

private val CardShape = RoundedCornerShape(10.dp)

@Composable
internal fun DashboardCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(WearPalette.Card)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        content()
    }
}

@Composable
internal fun MetricTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(WearPalette.Card)
            .padding(10.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $value" }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = WearPalette.Accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.title3,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.caption2,
            color = WearPalette.SecondaryText,
            maxLines = 1
        )
    }
}

internal fun WearServiceState.color() = when (this) {
    WearServiceState.READY -> WearPalette.Success
    WearServiceState.WARNING -> WearPalette.Warning
    WearServiceState.NOT_CONFIGURED -> WearPalette.Muted
}

@Composable
internal fun ServiceRow(service: WearServiceSummary) {
    DashboardCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(service.state.color())
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = service.name,
                    style = MaterialTheme.typography.button,
                    maxLines = 1
                )
                Text(
                    text = service.detail,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DownloadRow(item: WearDownloadItem) {
    DashboardCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.caption1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${item.progressPercent}%",
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            ProgressBar(fraction = item.progressFraction)
            Row {
                Text(
                    text = item.status,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = item.timeLeft,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun ProgressBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(WearPalette.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(4.dp)
                .clip(CircleShape)
                .background(WearPalette.Accent)
        )
    }
}

@Composable
internal fun UpcomingRow(item: WearUpcomingItem, today: LocalDate) {
    DashboardCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(WearPalette.Accent.copy(alpha = 0.16f))
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = WearDashboardMapper.relativeDateText(item.date, today),
                    style = MaterialTheme.typography.caption2,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.button,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.kind.label} · ${item.detail}",
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun EmptyStateCard(title: String, subtitle: String) {
    DashboardCard {
        Column {
            Text(text = title, style = MaterialTheme.typography.caption1, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.caption2,
                color = WearPalette.SecondaryText
            )
        }
    }
}
