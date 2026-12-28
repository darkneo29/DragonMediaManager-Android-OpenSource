package com.example.mediamanager.ui.components.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import coil.compose.AsyncImage
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface as SurfaceColor
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.Warning

/**
 * TV-optimized dimensions for media cards.
 * Compact sizes to show more content on screen while maintaining readability.
 */
object TvCardSize {
    val PosterWidth = 140.dp
    val PosterHeight = 210.dp
    val LargePosterWidth = 180.dp
    val LargePosterHeight = 270.dp
}

/**
 * TV-optimized media card with D-pad focus support.
 * Larger size and prominent focus indicators for TV viewing distance.
 */
@Composable
fun TvMediaCard(
    title: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    width: Dp = TvCardSize.PosterWidth,
    height: Dp = TvCardSize.PosterHeight,
    isInLibrary: Boolean = false,
    onClick: () -> Unit = {}
) {
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx().coerceAtLeast(1) }
    val heightPx = with(density) { height.roundToPx().coerceAtLeast(1) }
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = widthPx,
        heightPx = heightPx
    )

    Surface(
        onClick = onClick,
        modifier = modifier.size(width, height),
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(12.dp)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = CardBackground,
            focusedContainerColor = CardBackground
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Secondary),
                shape = RoundedCornerShape(12.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = 1.08f
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Secondary.copy(alpha = 0.5f),
                elevation = 16.dp
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Poster image
            if (posterRequest != null) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                // Placeholder when no poster
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CardBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = TextMuted
                    )
                }
            }

            // Gradient overlay at bottom for title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Title at bottom
            Text(
                text = title,
                fontSize = 14.sp,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            )

            // In-library checkmark badge
            if (isInLibrary) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "In Library",
                        modifier = Modifier.size(20.dp),
                        tint = Success
                    )
                }
            }
        }
    }
}

/**
 * TV-optimized bookshelf card for library items.
 * Shows more metadata suitable for TV display while decoding each poster once.
 */
@Composable
fun TvBookshelfCard(
    title: String,
    subtitle: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    statusLabel: String? = null,
    statusColor: Color = TextMuted,
    subtitleWarning: Boolean = false,
    onClick: () -> Unit = {}
) {
    val cardHeight = TvLayout.bookshelfCardHeight()
    val posterHeight = cardHeight - 32.dp
    val posterWidth = posterHeight * 0.66f
    val density = LocalDensity.current
    val posterWidthPx = with(density) { posterWidth.roundToPx().coerceAtLeast(1) }
    val posterHeightPx = with(density) { posterHeight.roundToPx().coerceAtLeast(1) }
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = posterWidthPx,
        heightPx = posterHeightPx
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight),
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(12.dp)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = CardBackground,
            focusedContainerColor = CardBackground
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, Secondary),
                shape = RoundedCornerShape(12.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = 1.05f
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Secondary.copy(alpha = 0.4f),
                elevation = 12.dp
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            CardBackground,
                            SurfaceColor.copy(alpha = 0.9f)
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Poster thumbnail (single downsampled decode)
                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = title,
                        modifier = Modifier
                            .size(width = posterWidth, height = posterHeight)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = posterWidth, height = posterHeight)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.size(16.dp))

                // Title and subtitle
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 20.sp,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        fontSize = 15.sp,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    statusLabel?.let {
                        TvStatusBadge(
                            text = it,
                            color = statusColor
                        )
                    }
                    if (subtitleWarning) {
                        TvStatusBadge(
                            text = "Subtitles",
                            color = Warning
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvStatusBadge(
    text: String,
    color: Color
) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}
