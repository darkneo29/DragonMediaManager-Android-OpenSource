package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.cardPressEffect

val DashboardPosterWidth = 130.dp
val DashboardPosterHeight = 195.dp

/**
 * Poster card used by Home rows (iOS `DashboardCard`): 130x195 poster with 12dp corners, an optional
 * purple badge in the top-trailing corner, then a one-line title and muted subtitle.
 */
@Composable
fun DashboardCard(
    title: String,
    subtitle: String?,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    placeholderIcon: ImageVector = Icons.Filled.Movie
) {
    val density = LocalDensity.current
    val request = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = with(density) { DashboardPosterWidth.roundToPx() },
        heightPx = with(density) { DashboardPosterHeight.roundToPx() }
    )
    Column(
        modifier = modifier
            .width(DashboardPosterWidth)
            .cardPressEffect(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(DashboardPosterWidth, DashboardPosterHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(CardBackground),
            contentAlignment = Alignment.Center
        ) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(DashboardPosterWidth, DashboardPosterHeight)
                )
            } else {
                Icon(placeholderIcon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
            }
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = AppTypography.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Primary.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = AppTypography.Caption.copy(fontSize = 11.sp),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
