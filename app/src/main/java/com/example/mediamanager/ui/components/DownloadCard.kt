package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.IconButton
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.ui.screens.downloads.DownloadsFormatting
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

/** iOS `DownloadCard` status colour. */
fun DownloadStatus.accentColor(): Color = when (this) {
    DownloadStatus.DOWNLOADING -> Secondary
    DownloadStatus.PAUSED -> Warning
    DownloadStatus.QUEUED -> TextMuted
    DownloadStatus.COMPLETED -> Success
    DownloadStatus.FAILED -> Error
    DownloadStatus.EXTRACTING, DownloadStatus.VERIFYING -> Primary
}

fun DownloadStatus.label(): String = name.lowercase().replaceFirstChar { it.uppercase() }

/** Tinted capsule with a status dot (iOS `StatusPill`). */
@Composable
fun DownloadStatusPill(status: DownloadStatus, modifier: Modifier = Modifier) {
    TintedCapsule(text = status.label(), color = if (status == DownloadStatus.QUEUED) TextSecondary else status.accentColor(), modifier = modifier)
}

/** Generic tinted capsule chip: dot + label on a 15% tint of [color]. */
@Composable
fun TintedCapsule(text: String, color: Color, modifier: Modifier = Modifier, showDot: Boolean = true) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showDot) Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text, style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
    }
}

/**
 * SABnzbd queue row (iOS `DownloadCard`): name, status pill, category, pause/resume and delete
 * buttons, gradient progress bar and a stats row (percent, size, speed, time left).
 *
 * @param download Queue slot
 * @param speedBytesPerSec Queue-level speed, shown while this item is downloading
 * @param onPauseResume Pause (downloading/queued) or resume (paused) this item
 * @param onDelete Delete this item (callers should confirm first)
 */
@Composable
fun DownloadCard(
    download: Download,
    onPauseResume: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    speedBytesPerSec: Long = 0L
) {
    val statusColor = download.status.accentColor()
    val borderColor = when (download.status) {
        DownloadStatus.DOWNLOADING -> Secondary
        DownloadStatus.PAUSED -> Warning
        DownloadStatus.FAILED -> Error
        else -> DividerColor
    }
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground, shape)
            .border(1.dp, borderColor.copy(alpha = 0.3f), shape)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = download.name,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    DownloadStatusPill(download.status)
                    if (download.category.isNotBlank() && download.category != "*") {
                        Text(
                            text = download.category,
                            style = AppTypography.Caption,
                            color = TextMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Surface)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(Spacing.xs))
            val pauseIcon = when (download.status) {
                DownloadStatus.PAUSED -> Icons.Filled.PlayArrow
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> Icons.Filled.Pause
                else -> Icons.Filled.Refresh
            }
            SquareActionButton(
                icon = pauseIcon,
                tint = TextSecondary,
                description = if (download.status == DownloadStatus.PAUSED) "Resume download" else "Pause download",
                onClick = onPauseResume
            )
            Spacer(Modifier.width(Spacing.xs))
            SquareActionButton(icon = Icons.Outlined.Delete, tint = Error, description = "Delete download", onClick = onDelete)
        }

        // Progress bar
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Surface)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(download.progress.takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: 0f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(statusColor, statusColor.copy(alpha = 0.7f))))
            )
        }

        // Stats row
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                "${DownloadsFormatting.percent(download.progress)}%",
                style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Spacer(Modifier.weight(1f))
            val sizeText = if (download.totalMb > 0) {
                "${DownloadsFormatting.megabytes(download.totalMb - download.leftMb)} / ${DownloadsFormatting.megabytes(download.totalMb)}"
            } else {
                "${download.sizeLeft} left of ${download.size}"
            }
            StatItem(Icons.Filled.ArrowCircleDown, Secondary, sizeText)
            if (download.status == DownloadStatus.DOWNLOADING && speedBytesPerSec > 0) {
                Dot()
                StatItem(Icons.Filled.Speed, Secondary, DownloadsFormatting.speed(speedBytesPerSec))
            }
            val timeLeft = download.timeLeft.ifBlank { download.eta }
            if (timeLeft.isNotBlank()) {
                Dot()
                StatItem(Icons.Filled.Schedule, TextMuted, timeLeft)
            }
        }
    }
}

@Composable
private fun SquareActionButton(icon: ImageVector, tint: Color, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(Surface)
            .semantics { contentDescription = description }
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun StatItem(icon: ImageVector, iconTint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(12.dp))
        Text(text, style = AppTypography.Caption, color = TextSecondary, maxLines = 1)
    }
}

@Composable
internal fun Dot() {
    Text("•", style = AppTypography.Caption, color = TextMuted)
}
