package com.example.mediamanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.mediamanager.domain.releaseradar.ReleaseEvent
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.CardElevated
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.theme.cardPressEffect

/**
 * Calendar day cell (iOS `CalendarDayCell`): 32dp day number (purple fill when selected, cyan ring
 * for today) above purple (movies) / cyan (TV) dots. Leading/trailing days are dimmed.
 */
@Composable
fun CalendarDayCell(
    day: Int,
    isToday: Boolean,
    isSelected: Boolean,
    movieCount: Int,
    tvCount: Int,
    isCurrentMonth: Boolean,
    modifier: Modifier = Modifier,
    accessibilityLabel: String = day.toString(),
    onClick: () -> Unit = {}
) {
    val countsLabel = buildList {
        if (movieCount > 0) add("$movieCount movie release${if (movieCount == 1) "" else "s"}")
        if (tvCount > 0) add("$tvCount TV episode${if (tvCount == 1) "" else "s"}")
    }.joinToString(", ")
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.sm))
            .clickable(onClick = onClick)
            .alpha(if (isCurrentMonth) 1f else 0.3f)
            .padding(vertical = Spacing.xxs)
            .clearAndSetSemantics {
                contentDescription = listOf(accessibilityLabel, countsLabel).filter { it.isNotEmpty() }.joinToString(", ")
                selected = isSelected
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isSelected -> Modifier.background(Primary)
                        isToday -> Modifier.border(2.dp, Secondary, CircleShape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.toString(),
                style = AppTypography.Subheadline.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal),
                color = when {
                    isSelected -> Color.White
                    isToday -> Secondary
                    else -> TextPrimary
                }
            )
        }
        Row(
            modifier = Modifier.height(6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (movieCount > 0) Box(Modifier.size(6.dp).clip(CircleShape).background(Primary))
            if (tvCount > 0) Box(Modifier.size(6.dp).clip(CircleShape).background(Secondary))
        }
    }
}

/**
 * Selected-day event card (iOS `CalendarEventCard`): poster, title, year, type badge and a
 * "★ Radar" marker when the title is followed in Release Radar.
 */
@Composable
fun CalendarEventCard(
    event: ReleaseEvent,
    isFollowed: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val typeColor = if (event.isMovie) Primary else Secondary
    val typeIcon = if (event.isMovie) Icons.Filled.Movie else Icons.Filled.Tv
    val density = LocalDensity.current
    val request = rememberPosterImageRequest(
        url = event.posterUrl,
        widthPx = with(density) { 50.dp.roundToPx() },
        heightPx = with(density) { 75.dp.roundToPx() }
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .border(BorderStroke(1.dp, typeColor.copy(alpha = 0.3f)), RoundedCornerShape(Radius.md))
            .cardPressEffect(onClick = onClick)
            .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp, 75.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CardElevated),
            contentAlignment = Alignment.Center
        ) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(50.dp, 75.dp)
                )
            } else {
                Icon(typeIcon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                text = event.title,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = event.year.toString(),
                style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
                color = typeColor
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(typeColor.copy(alpha = 0.15f))
                    .padding(horizontal = Spacing.xs, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
            ) {
                Icon(typeIcon, contentDescription = null, tint = typeColor, modifier = Modifier.size(10.dp))
                Text(
                    text = event.type.label,
                    style = AppTypography.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = typeColor
                )
            }
            if (isFollowed) {
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = Warning, modifier = Modifier.size(10.dp))
                    Text(
                        text = "Radar",
                        style = AppTypography.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = Warning
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** Movies / TV Shows color legend under the month grid. */
@Composable
fun CalendarLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendEntry(Primary, "Movies")
        LegendEntry(Secondary, "TV Shows")
    }
}

@Composable
private fun LegendEntry(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(Spacing.xxs))
        Text(label, style = AppTypography.Caption, color = TextSecondary)
    }
}
