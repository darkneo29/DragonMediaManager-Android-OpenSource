package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.mediamanager.ui.theme.ComponentSize
import com.example.mediamanager.ui.theme.StatusAvailable
import com.example.mediamanager.ui.theme.StatusDownloading
import com.example.mediamanager.ui.theme.StatusMissing
import com.example.mediamanager.ui.theme.StatusUnmonitored

/**
 * Status types for media items.
 */
enum class MediaStatus {
    AVAILABLE,      // Has file - Green
    DOWNLOADING,    // In progress - Cyan
    MISSING,        // Not downloaded - Yellow
    UNMONITORED     // Not monitored - Gray
}

/**
 * A small colored dot indicating the status of a media item.
 * Used in BookshelfCards to show download/monitored status.
 *
 * @param status The current status of the media item
 * @param modifier Modifier for the badge
 * @param size Size of the dot (default is StatusDotSize = 10.dp)
 */
@Composable
fun StatusBadge(
    status: MediaStatus,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = ComponentSize.StatusDotSize
) {
    val color = when (status) {
        MediaStatus.AVAILABLE -> StatusAvailable
        MediaStatus.DOWNLOADING -> StatusDownloading
        MediaStatus.MISSING -> StatusMissing
        MediaStatus.UNMONITORED -> StatusUnmonitored
    }

    val statusText = when (status) {
        MediaStatus.AVAILABLE -> "Available"
        MediaStatus.DOWNLOADING -> "Downloading"
        MediaStatus.MISSING -> "Missing"
        MediaStatus.UNMONITORED -> "Unmonitored"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = "Status: $statusText" }
    )
}

/**
 * A small colored dot for calendar event indicators.
 * Used in CalendarDayCell to show movie/TV releases.
 *
 * @param color The color of the dot
 * @param modifier Modifier for the badge
 */
@Composable
fun EventDot(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(ComponentSize.StatusDotSmall)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = "Event indicator" }
    )
}
