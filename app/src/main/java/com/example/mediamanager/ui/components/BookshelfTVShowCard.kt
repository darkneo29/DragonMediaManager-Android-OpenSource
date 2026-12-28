package com.example.mediamanager.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.ComponentSize
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.cardPressEffect

/**
 * Horizontal card for TV shows in the library list.
 * Shows poster, title, year, network, season count, overview, and status indicator.
 *
 * @param title TV show title
 * @param year First aired year
 * @param network Network name (e.g., "HBO", "Netflix")
 * @param seasonCount Number of seasons
 * @param overview Short description
 * @param posterUrl URL for the poster image
 * @param status Current status (available, downloading, missing, unmonitored)
 * @param modifier Modifier for the card
 * @param onClick Callback when card is clicked
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfTVShowCard(
    title: String,
    year: Int?,
    network: String?,
    seasonCount: Int?,
    overview: String?,
    posterUrl: String?,
    status: MediaStatus,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    /** Optional long-press (e.g. enter bulk selection). */
    onLongClick: (() -> Unit)? = null,
    /** Selection checkmark shown when non-null (bulk selection mode). */
    isChecked: Boolean? = null
) {
    val density = LocalDensity.current
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = with(density) { ComponentSize.BookshelfPosterWidth.roundToPx() },
        heightPx = with(density) { ComponentSize.BookshelfPosterHeight.roundToPx() }
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(ComponentSize.BookshelfCardHeight)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.cardPressEffect(onClick = onClick)
                }
            ),
        shape = RoundedCornerShape(Radius.md),
        border = AppGradients.cardBorderStroke,
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            // Poster with status badge
            Box {
                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = title,
                        modifier = Modifier
                            .width(ComponentSize.BookshelfPosterWidth)
                            .height(ComponentSize.BookshelfPosterHeight)
                            .clip(RoundedCornerShape(Radius.sm)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(ComponentSize.BookshelfPosterWidth)
                            .height(ComponentSize.BookshelfPosterHeight)
                            .clip(RoundedCornerShape(Radius.sm))
                            .background(CardBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            modifier = Modifier.size(ComponentSize.IconLarge),
                            tint = TextMuted
                        )
                    }
                }

                // Status dot in top-right of poster
                StatusBadge(
                    status = status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Spacing.xxs)
                )
                if (isChecked != null) {
                    SelectionCheckmark(
                        isChecked = isChecked,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(Spacing.xxs)
                    )
                }
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            // Content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                // Title
                Text(
                    text = title,
                    style = AppTypography.Subheadline.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(Spacing.xxs))

                // Year, network, and season count
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (year != null) {
                        Text(
                            text = year.toString(),
                            style = AppTypography.Caption,
                            color = Secondary
                        )
                    }
                    if (year != null && network != null) {
                        Text(
                            text = " • ",
                            style = AppTypography.Caption,
                            color = TextMuted
                        )
                    }
                    if (network != null) {
                        Text(
                            text = network,
                            style = AppTypography.Caption,
                            color = TextSecondary
                        )
                    }
                    if ((year != null || network != null) && seasonCount != null) {
                        Text(
                            text = " • ",
                            style = AppTypography.Caption,
                            color = TextMuted
                        )
                    }
                    if (seasonCount != null) {
                        Text(
                            text = "$seasonCount season${if (seasonCount != 1) "s" else ""}",
                            style = AppTypography.Caption,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xs))

                // Overview
                if (overview != null) {
                    Text(
                        text = overview,
                        style = AppTypography.Caption.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        ),
                        color = TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
