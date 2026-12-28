package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.AdaptiveDimensions
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.cardPressEffect
import com.example.mediamanager.ui.util.LocalWindowSizeClass

/**
 * A poster card used for trending sections on the Dashboard.
 * Phones use 120dp × 180dp. Unfolded and expanded windows use a 30% denser
 * presentation so additional items remain visible in each carousel.
 *
 * @param title The media title
 * @param posterUrl URL for the poster image
 * @param modifier Modifier for the card
 * @param isInLibrary Whether this item is already in the user's library
 * @param onClick Callback when card is clicked
 */
@Composable
fun MediaCard(
    title: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    isInLibrary: Boolean = false,
    onClick: () -> Unit = {}
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val isDense = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val cardWidth = AdaptiveDimensions.mediaCardWidth(windowSizeClass)
    val cardHeight = AdaptiveDimensions.mediaCardHeight(windowSizeClass)
    val cardRadius = if (isDense) Radius.sm else Radius.md
    val overlayHeight = if (isDense) 42.dp else 60.dp
    val titlePadding = if (isDense) 6.dp else Spacing.xs
    val titleStyle = if (isDense) {
        AppTypography.Caption.copy(fontSize = 10.sp, lineHeight = 12.sp)
    } else {
        AppTypography.Caption
    }
    val badgePadding = if (isDense) 4.dp else Spacing.xs
    val badgeSize = if (isDense) 20.dp else 24.dp
    val badgeIconSize = if (isDense) 16.dp else 20.dp
    val density = LocalDensity.current
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = with(density) { cardWidth.roundToPx() },
        heightPx = with(density) { cardHeight.roundToPx() }
    )

    Card(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .cardPressEffect(onClick = onClick),
        shape = RoundedCornerShape(cardRadius),
        border = AppGradients.cardBorderStroke,
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 4.dp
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
                        .clip(RoundedCornerShape(cardRadius)),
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
                        modifier = Modifier.size(if (isDense) 34.dp else 48.dp),
                        tint = TextMuted
                    )
                }
            }

            // Gradient overlay at bottom for title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(overlayHeight)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            )

            // Title at bottom
            Text(
                text = title,
                style = titleStyle,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(titlePadding)
            )

            // In-library checkmark badge
            if (isInLibrary) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "In Library",
                        modifier = Modifier.size(badgeIconSize),
                        tint = Success
                    )
                }
            }
        }
    }
}
