package com.example.mediamanager.ui.screens.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mediamanager.domain.model.ArrActivityRecord
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.TintedCapsule
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.util.formatFileSize

/** Speed-limit menu choices (percent of SABnzbd's configured maximum). */
val SpeedLimitPercents = listOf(100, 75, 50, 25)

/**
 * iOS queue controls header: Pause/Resume Queue capsule (amber while running, green while
 * paused), Speed Limit menu (cyan), "● Live" indicator and the current speed capsule.
 */
@Composable
fun QueueControlsHeader(
    isPaused: Boolean,
    isUpdating: Boolean,
    isLive: Boolean,
    speedBytesPerSec: Long,
    onTogglePause: () -> Unit,
    onSpeedLimit: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val pauseTint = if (isPaused) Success else Warning
        CapsuleButton(
            text = if (isPaused) "Resume Queue" else "Pause Queue",
            icon = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            tint = pauseTint,
            enabled = !isUpdating,
            onClick = onTogglePause
        )
        Box {
            CapsuleButton(
                text = "Speed Limit",
                icon = Icons.Filled.Speed,
                tint = Secondary,
                enabled = !isUpdating,
                filled = false,
                onClick = { menuOpen = true }
            )
            AdaptiveDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                SpeedLimitPercents.forEach { percent ->
                    DropdownMenuItem(
                        text = { Text("$percent% of Maximum") },
                        onClick = { menuOpen = false; onSpeedLimit(percent) }
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (isLive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Live updates every five seconds" }
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Success))
                Text("Live", style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = Success)
            }
        }
        if (speedBytesPerSec > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(Secondary.copy(alpha = 0.15f))
                    .padding(horizontal = Spacing.xs, vertical = 4.dp)
            ) {
                Icon(Icons.Filled.ArrowCircleDown, contentDescription = null, tint = Secondary, modifier = Modifier.size(12.dp))
                Text(
                    DownloadsFormatting.speed(speedBytesPerSec),
                    style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                    color = Secondary
                )
            }
        }
    }
}

@Composable
private fun CapsuleButton(
    text: String,
    icon: ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    filled: Boolean = true
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.sm))
            .background(if (filled) tint.copy(alpha = 0.15f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Spacing.xs, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val color = if (enabled) tint else tint.copy(alpha = 0.5f)
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1)
    }
}

/** iOS `DownloadsSectionHeader`. */
@Composable
fun DownloadsSectionHeader(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(14.dp))
        Text(title, style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
    }
}

private fun serviceIcon(service: String) = if (service == "Radarr") Icons.Filled.Movie else Icons.Filled.Tv
private fun serviceTint(service: String) = if (service == "Radarr") Primary else Secondary

/** "X left of Y • time left" line for a Radarr/Sonarr queue record. */
fun ArrQueueItem.remainingText(): String = buildString {
    append("${sizeLeft.formatFileSize()} left of ${size.formatFileSize()}")
    if (timeLeft.isNotBlank()) append(" • $timeLeft")
}

/**
 * iOS `ActivityQueueCard`: title, remove button, progress bar, status capsule, remaining size
 * and time, and any status messages/warnings. Remove asks "Remove and Block Release" vs
 * "Remove from Queue Only".
 */
@Composable
fun ActivityQueueCard(item: ArrQueueItem, onRemove: (blocklist: Boolean) -> Unit, modifier: Modifier = Modifier) {
    var confirm by remember(item.id, item.title) { mutableStateOf(false) }
    val statusColor = if (item.hasIssue) Warning else Secondary
    GradientBorderCard(modifier = modifier.fillMaxWidth(), cornerRadius = Radius.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(serviceIcon(item.service), contentDescription = null, tint = serviceTint(item.service), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(
                item.title,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { confirm = true }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Cancel, contentDescription = "Remove from queue", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(DividerColor)) {
            Box(Modifier.fillMaxWidth(item.progress).height(4.dp).clip(RoundedCornerShape(2.dp)).background(statusColor))
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintedCapsule(item.statusDisplay.ifBlank { "Queued" }, statusColor, showDot = false)
            Spacer(Modifier.weight(1f))
            Text(item.remainingText(), style = AppTypography.Caption, color = TextMuted, maxLines = 1)
        }
        val messages = (item.statusMessages + listOfNotNull(item.errorMessage)).distinct()
        messages.forEach { message ->
            Spacer(Modifier.height(Spacing.xxs))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Warning, modifier = Modifier.size(10.dp))
                Text(message, style = AppTypography.Caption, color = Warning)
            }
        }
    }
    if (confirm) {
        AdaptiveAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove download?") },
            text = { Text("Remove “${item.title}” from ${item.service}? Blocking also prevents this release from being grabbed again.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { confirm = false; onRemove(true) }) { Text("Remove and Block Release", color = Error) }
                    TextButton(onClick = { confirm = false; onRemove(false) }) { Text("Remove from Queue Only", color = Error) }
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

/** iOS `ArrActivityCard` for Arr history and blocklist records. */
@Composable
fun ArrActivityCard(record: ArrActivityRecord, canDelete: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    GradientBorderCard(modifier = modifier.fillMaxWidth(), cornerRadius = Radius.md) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                serviceIcon(record.service),
                contentDescription = record.service,
                tint = serviceTint(record.service),
                modifier = Modifier.width(24.dp)
            )
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    record.displayTitle,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val date = record.epochMillis?.let { DownloadsFormatting.activityDate(it) }
                Text(
                    listOfNotNull(record.eventLabel, date).joinToString(" • "),
                    style = AppTypography.Caption,
                    color = TextMuted
                )
                record.message?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = AppTypography.Caption, color = Warning, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove from blocklist", tint = Error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SearchIconButton(isSearching: Boolean, onSearch: () -> Unit, filled: Boolean) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(if (filled) Primary else Primary.copy(alpha = 0.15f))
            .clickable(enabled = !isSearching, onClick = onSearch)
            .semantics { contentDescription = "Search" },
        contentAlignment = Alignment.Center
    ) {
        if (isSearching) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = if (filled) Color.White else Primary)
        } else {
            Icon(Icons.Filled.Search, contentDescription = null, tint = if (filled) Color.White else Primary, modifier = Modifier.size(18.dp))
        }
    }
}

/** iOS `WantedMovieCard`. */
@Composable
fun WantedMovieCard(item: WantedItem.Movie, isSearching: Boolean, onOpen: () -> Unit, onSearch: () -> Unit) {
    GradientBorderCard(modifier = Modifier.fillMaxWidth(), cornerRadius = Radius.md, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    item.movieTitle,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(item.year.takeIf { it > 0 }?.toString(), "Monitored").joinToString(" • "),
                    style = AppTypography.Caption,
                    color = TextMuted
                )
            }
            SearchIconButton(isSearching, onSearch, filled = false)
        }
    }
}

/** iOS `WantedEpisodeCard`. */
@Composable
fun WantedEpisodeCard(item: WantedItem.Episode, isSearching: Boolean, onOpen: () -> Unit, onSearch: () -> Unit) {
    GradientBorderCard(modifier = Modifier.fillMaxWidth(), cornerRadius = Radius.md, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.seriesTitle,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "S%02dE%02d".format(item.seasonNumber, item.episodeNumber),
                        style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                        color = Secondary
                    )
                    if (item.episodeTitle.isNotBlank()) {
                        Text("•", style = AppTypography.Caption, color = TextMuted)
                        Text(item.episodeTitle, style = AppTypography.Caption, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                item.airDate?.takeIf { it.isNotBlank() }?.let { airDate ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = TextMuted, modifier = Modifier.size(10.dp))
                        Text(airDate.take(10), style = AppTypography.Caption, color = TextMuted)
                    }
                }
            }
            SearchIconButton(isSearching, onSearch, filled = true)
        }
    }
}

/** Bazarr "Subtitle Gaps" row (kept from the previous Downloads screen). */
@Composable
fun SubtitleWantedItemCard(item: BazarrWantedItem, onOpen: () -> Unit, onDownloadMissing: () -> Unit) {
    GradientBorderCard(modifier = Modifier.fillMaxWidth(), cornerRadius = Radius.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Filled.Subtitles, contentDescription = null, tint = Secondary, modifier = Modifier.size(16.dp))
            Text(
                item.title,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(Spacing.xxs))
        val count = item.missingSubtitles.size
        Text(
            "$count missing subtitle ${if (count == 1) "language" else "languages"}",
            style = AppTypography.Caption,
            color = Warning
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            TextButton(onClick = onDownloadMissing) { Text("Download Missing", color = Primary) }
            TextButton(onClick = onOpen) {
                Text(
                    when (item) {
                        is BazarrWantedItem.Movie -> "Open Movie"
                        is BazarrWantedItem.Episode -> "Open Series"
                    },
                    color = Secondary
                )
            }
        }
    }
}
