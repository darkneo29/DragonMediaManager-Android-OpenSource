package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.ui.screens.downloads.DownloadsFormatting
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary

/**
 * SABnzbd history row (iOS `HistoryCard`): status icon, name, status + category, size,
 * download time, completed date, failure message and a delete button.
 */
@Composable
fun HistoryCard(
    item: HistoryItem,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = item.status.lowercase()
    val (color, icon, label) = when (status) {
        "completed" -> Triple(Success, Icons.Filled.CheckCircle, "Completed")
        "failed" -> Triple(Error, Icons.Filled.Cancel, "Failed")
        else -> Triple(TextSecondary, Icons.Filled.Circle, item.status.replaceFirstChar { it.uppercase() })
    }
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground, shape)
            .border(1.dp, DividerColor, shape)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                item.name,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(color))
                    Text(label, style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium), color = color)
                }
                if (item.category.isNotBlank() && item.category != "*") {
                    Dot()
                    Text(item.category, style = AppTypography.Caption, color = TextMuted)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Detail(Icons.Filled.Description, item.size)
                if (item.downloadTime > 0) {
                    Dot()
                    Detail(Icons.Filled.Schedule, DownloadsFormatting.duration(item.downloadTime))
                }
                if (item.completedTimestamp > 0) {
                    Dot()
                    Text(
                        DownloadsFormatting.completedDate(item.completedTimestamp),
                        style = AppTypography.Caption,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
            item.failMessage?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = AppTypography.Caption, color = Error, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.Cancel, contentDescription = "Delete history item", tint = TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Detail(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(10.dp))
        Text(text, style = AppTypography.Caption, color = TextSecondary, maxLines = 1)
    }
}
